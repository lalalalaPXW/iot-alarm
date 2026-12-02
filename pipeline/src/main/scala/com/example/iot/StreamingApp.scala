package com.example.iot

import java.sql.{Connection, DriverManager, PreparedStatement}
import java.time.format.DateTimeFormatter
import java.time.LocalDateTime

import org.apache.spark.sql.functions._
import org.apache.spark.sql.streaming.StreamingQuery
import org.apache.spark.sql.types._
import org.apache.spark.sql.{DataFrame, Row, SparkSession}
import redis.clients.jedis.Jedis

/**
 * 温湿度实时处理（Spark Structured Streaming）
 *
 * ────────────────────────────────────────────────────────────────
 * 数据流：
 *
 *   Kafka topic iot_msg
 *          │  每条消息是一个 JSON 字符串
 *          ▼
 *   from_json 解析出四个字段（device_id / temperature / humidity / timestamp）
 *          │
 *          ├──► 全部读数   ──► MySQL taha.tah           （历史，供统计）
 *          ├──► 超阈值报警 ──► MySQL taha.alarm          （历史）
 *          │                  + Redis iot:alarm:last     （每台设备最新一条）
 *          │                  + Redis iot:alarm:feed     （全局最新 50 条）
 *          └──► 三个统计   ──► 控制台                     （实验要求的输出）
 * ────────────────────────────────────────────────────────────────
 *
 * 为什么「最新报警」要单独写 Redis：
 *   大屏要的是「现在这一刻谁在报警」，查询频率高、只关心最近几条。
 *   每次都去 MySQL 里 order by event_time desc limit 5，数据量大时很慢；
 *   Redis 的 HASH / LIST 读写都是 O(1)，正好承担这种「热数据」。
 *   历史数据仍然完整落在 MySQL，两者互补。
 *
 * 运行：
 *   spark-submit --class com.example.iot.StreamingApp --master "local[2]" target/iot-pipeline-0.1.0.jar
 *
 * Windows 注意：需要设置 HADOOP_HOME（否则写 checkpoint 时可能报 NativeIO 相关错误）。
 */
object StreamingApp {

  // ==================== 一、配置 ====================

  /** Kafka 地址与 topic，与 Producer 保持一致 */
  private val BROKER = "localhost:9092"
  private val TOPIC = "iot_msg"

  /**
   * MySQL 连接串
   *
   * 几个参数不是可有可无的：
   *   useUnicode + characterEncoding=utf8  → 中文不乱码（设备位置、审计原因都是中文）
   *   serverTimezone=Asia/Shanghai         → 时间不错 8 小时
   *   useSSL=false                         → 本地连接不需要加密，关掉省得报证书错误
   *   allowPublicKeyRetrieval=true         → MySQL 8 默认 caching_sha2 认证，不加会连不上
   */
  private val MYSQL_URL =
    "jdbc:mysql://localhost:3306/taha?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
  private val MYSQL_USER = "root"
  private val MYSQL_PASS = "123456"

  // ==================== 二、Redis 键设计 ====================
  //
  // 两个结构各有用途，缺一不可：
  //
  //   iot:alarm:last   HASH   field=device_id, value=该设备最新一条报警 JSON
  //                           → 回答「sensor_007 现在什么情况」这类问题，O(1) 取单台
  //
  //   iot:alarm:feed   LIST   全局最新报警，新的从左边 push（LPUSH），保留 50 条
  //                           → 回答「最近这一分钟都发生了什么」，直接 LRANGE 0 49
  //
  // 只为「全局最新」做一个 LIST 是不够的：同一台设备连续报警时，
  // 50 条里可能有一半是同一条设备的，看不出别的设备有没有事。所以要额外维护 HASH。
  private val REDIS_HOST = "localhost"
  private val REDIS_PORT = 6379
  private val REDIS_KEY_LAST = "iot:alarm:last"
  private val REDIS_KEY_FEED = "iot:alarm:feed"
  private val REDIS_FEED_SIZE = 50

  // ==================== 三、报警阈值 ====================
  //
  // 写成常量而不是散落在表达式里，好处：
  //   1. 改阈值只改一处
  //   2. 阈值同时要写进 alarm 表的 threshold 字段，用同一份常量能保证「判定值」和「记录值」永远一致
  //
  // 判定规则（一条读数可能同时触发 TEMP 和 HUM 两条报警）：
  //   温度 > 30 且 <= 40 → WARNING ；> 40 → CRITICAL
  //   湿度 > 60 且 <= 75 → WARNING ；> 75 → CRITICAL
  private val TEMP_WARN = 30.0
  private val TEMP_CRIT = 40.0
  private val HUM_WARN = 60.0
  private val HUM_CRIT = 75.0

  /**
   * checkpoint 目录
   *
   * Structured Streaming 靠它记录「每个查询消费到 Kafka 哪个 offset」，
   * 重启后从断点继续，不会重复消费也不会丢数据。
   * 注意：换目录等于换任务，会把历史数据重新消费一遍，所以路径要固定。
   */
  private val CKPT = "checkpoint"

  /** 输出到 Redis 的时间格式，和后端 Jackson 的解析格式对应 */
  private val FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

  // ==================== 四、主流程 ====================

  def main(args: Array[String]): Unit = {
    /**
     * 创建 SparkSession
     *
     * master 的作用：spark-submit 会通过 -Dspark.master 传进来；
     * 直接用 IDEA 运行时没有这个参数，就默认 local[2]（本地两线程，模拟两个 executor）。
     *
     * shuffle.partitions 默认是 200，本地跑 1 秒一批的数据量没必要开这么多分区，
     * 每个分区都会产生调度开销，降到 4 明显更顺。
     */
    val master = sys.props.getOrElse("spark.master", "local[2]")
    val spark = SparkSession
      .builder()
      .appName("IotStreaming")
      .master(master)
      .config("spark.sql.shuffle.partitions", "4")
      .getOrCreate()

    // Spark 默认打一堆 INFO 日志，会把我们自己的统计输出淹掉，调到 WARN
    spark.sparkContext.setLogLevel("WARN")

    /**
     * 显式声明 JSON 结构
     *
     * 流数据不能用 inferSchema（要扫全量数据才能推断类型，流上做不到），
     * 而且显式声明能避免「某条数据 temperature 是整数 30，类型被推断成 int」之类的坑。
     * 字段名必须和 Producer 拼的 JSON 完全一致，Spark 是按名字取值的。
     */
    val schema = new StructType()
      .add("device_id", StringType)
      .add("temperature", DoubleType)
      .add("humidity", DoubleType)
      .add("timestamp", StringType)

    // ---------- 读 Kafka ----------
    /**
     * format("kafka") 是 Spark 官方的 Kafka 连接器（spark-sql-kafka-0-10），
     * 它把每条消息解成一个 DataFrame，固定包含 key / value / topic / partition / offset / timestamp。
     * 其中 value 是二进制（Array[Byte]），所以后面要先 cast 成 string。
     *
     * startingOffsets=latest：只消费启动之后的新消息。
     * 这个选择对演示很关键——否则第一次运行会把 topic 里积压的历史全灌一遍，
     * 大屏瞬间几万条，看不出"实时"的效果。
     * 配合 checkpoint，重启后会从上次的 offset 继续，不会重读。
     */
    val raw = spark.readStream
      .format("kafka")
      .option("kafka.bootstrap.servers", BROKER)
      .option("subscribe", TOPIC)
      .option("startingOffsets", "latest")
      .load()

    /**
     * 解析 JSON 并补齐时间列
     *
     * from_json(value, schema) 把字符串解析成 struct 类型的列，起别名 d；
     * select("d.*") 把 struct 展开成四个独立列。
     *
     * to_timestamp 把 "2026-11-19 20:31:05" 这种字符串转成真正的 TimestampType，
     * 后面做窗口聚合必须用时间类型，字符串没法 groupBy window。
     *
     * filter 过滤掉解析失败的脏数据：解析失败时 from_json 返回 null，
     * 不过滤的话后续写库会抛空指针。
     */
    val parsed = raw
      .select(from_json(col("value").cast("string"), schema).as("d"))
      .select("d.*")
      .withColumn("event_time", to_timestamp(col("timestamp"), "yyyy-MM-dd HH:mm:ss"))
      .filter(col("device_id").isNotNull && col("event_time").isNotNull)

    // ---------- 报警流：温度 / 湿度 各算一遍，再合成一张表 ----------
    /**
     * 为什么不写成一条 SQL 的 OR 条件？
     *   因为温度超标的记录，alarm_type 是 TEMP、metric_value 是温度值；
     *   湿度超标的是 HUM、metric_value 是湿度值。
     *   两者的 metric_value 语义不同，用 union 分开构造最清晰，也便于各自带不同的 threshold。
     *
     * lit(...)：把字面量变成一个「常量列」，这样 select 出来的表结构才统一。
     * when(...).otherwise(...)：相当于 SQL 的 CASE WHEN，用来分 WARNING / CRITICAL。
     */
    val tempAlarms = parsed
      .filter(col("temperature") > TEMP_WARN)
      .select(
        col("device_id"),
        lit("TEMP").as("alarm_type"),
        col("temperature").as("metric_value"),
        lit(TEMP_WARN).as("threshold"),
        col("event_time"),
        when(col("temperature") > TEMP_CRIT, lit("CRITICAL"))
          .otherwise(lit("WARNING")).as("alarm_level")
      )

    val humAlarms = parsed
      .filter(col("humidity") > HUM_WARN)
      .select(
        col("device_id"),
        lit("HUM").as("alarm_type"),
        col("humidity").as("metric_value"),
        lit(HUM_WARN).as("threshold"),
        col("event_time"),
        when(col("humidity") > HUM_CRIT, lit("CRITICAL"))
          .otherwise(lit("WARNING")).as("alarm_level")
      )

    /** 合流：之后所有统计都只处理这一张 alarms 表 */
    val alarms = tempAlarms.union(humAlarms)

    // ================= 四.1 读数落库 =================
    /**
     * foreachBatch：每个微批（micro-batch）交给自定义函数处理。
     *
     * 为什么不用原生 JDBC sink（.format("jdbc")）？
     *   原生 sink 只能写一个目标，而报警这一路要同时写 MySQL 和 Redis，
     *   foreachBatch 里可以任意写 JDBC / Redis / HTTP，灵活性最高。
     *
     * 为什么再用 foreachPartition？
     *   foreachPartition 在「每个 executor 分区」里执行一次，
     *   连接对象建在分区内，一个分区只开一个连接、批量提交，
     *   比逐条 getConnection 快几十倍，也避免连接数爆炸。
     */
    val readingsQuery: StreamingQuery = parsed.writeStream
      .foreachBatch { (batch: DataFrame, batchId: Long) =>
        batch.select("device_id", "temperature", "humidity", "event_time")
          .foreachPartition { (rows: Iterator[Row]) =>
            // 显式写 (rows: Iterator[Row]) 是必须的：
            // 不写的话 Scala 在嵌套 lambda 里会把参数推断成 Object，编译报 "nonEmpty is not a member of Object"
            if (rows.nonEmpty) {
              withConnection { conn =>
                // INSERT IGNORE：靠表上的唯一键 (device_id, event_time) 去重。
                // Kafka 至少一次语义可能重复投递，用 IGNORE 让重复数据自动跳过，不会报错也不会写两条。
                val ps = conn.prepareStatement(
                  "INSERT IGNORE INTO tah (device_id, t_value, h_value, event_time) VALUES (?,?,?,?)")
                var n = 0
                rows.foreach { r =>
                  ps.setString(1, r.getAs[String]("device_id"))
                  // 表字段是 decimal(4,1)，用 BigDecimal 传比 double 精确
                  ps.setBigDecimal(2, BigDecimal(r.getAs[Double]("temperature")).bigDecimal)
                  ps.setBigDecimal(3, BigDecimal(r.getAs[Double]("humidity")).bigDecimal)
                  // 注意：Spark 3.5 里 Row 中的 timestamp 是 java.sql.Timestamp，
                  // 不是 LocalDateTime。写成 getAs[LocalDateTime] 会 ClassCastException。
                  ps.setTimestamp(4, r.getAs[java.sql.Timestamp]("event_time"))
                  ps.addBatch()
                  n += 1
                }
                ps.executeBatch()
                ps.close()
              }
            }
          }
        println(s"[batch $batchId] 读数已写入 tah")
      }
      .option("checkpointLocation", s"$CKPT/readings")
      .start()

    // ================= 四.2 报警落库 + Redis =================
    val alarmsQuery: StreamingQuery = alarms.writeStream
      .foreachBatch { (batch: DataFrame, batchId: Long) =>
        /**
         * 这里用 collect() 把整批数据拉到 driver，而不是 foreachPartition。
         * 原因：写 Redis 的 Jedis 连接在 driver 上建一次就够，批次数据量很小（每秒几条），
         * 分散到 executor 反而要建多个连接。如果数据量大，应该改成 foreachPartition + 连接池。
         */
        val rows = batch.collect()
        if (rows.nonEmpty) {
          // ---- 2.1 写 MySQL 历史 ----
          withConnection { conn =>
            val ps = conn.prepareStatement(
              "INSERT IGNORE INTO alarm (device_id, alarm_type, metric_value, threshold, event_time, alarm_level) VALUES (?,?,?,?,?,?)")
            rows.foreach(r => bindAlarm(ps, r))
            ps.executeBatch()
            ps.close()
          }

          // ---- 2.2 写 Redis 最新 ----
          val jedis = new Jedis(REDIS_HOST, REDIS_PORT)
          try {
            rows.foreach { r =>
              val json = alarmJson(r)
              // HASH：同一台设备反复报警时，只保留最后一条（HSET 是覆盖写）
              jedis.hset(REDIS_KEY_LAST, r.getAs[String]("device_id"), json)
              // LIST：LPUSH 从左边推入，最新的在最前面；配合 LTRIM 只留 50 条，防止无限增长
              jedis.lpush(REDIS_KEY_FEED, json)
            }
            jedis.ltrim(REDIS_KEY_FEED, 0, REDIS_FEED_SIZE - 1)
          } finally {
            jedis.close() // 无论成功失败都要关闭，否则连接泄漏
          }

          println(s"[batch $batchId] 报警 ${rows.length} 条 → MySQL + Redis")
        }
      }
      .option("checkpointLocation", s"$CKPT/alarms")
      .start()

    // ================= 四.3 控制台统计（实验要求的三项输出） =================
    //
    // 共同点：都是对流做聚合，所以必须
    //   a) withWatermark：告诉 Spark「事件时间最多迟到 2 分钟」，超时的数据丢弃，
    //      否则聚合状态会无限增长（每来一个新时间点都开一个窗口且永不关闭）
    //   b) outputMode("update")：只输出本批次有变化的行，控制台才不会刷屏
    //
    // 用 checkpoint 区分三个查询，各自记录各自的进度。

    // ---- 3.1 每分钟报警次数（窗口聚合：窗口起点 → 该窗口内的报警条数）----
    val byMinute = alarms
      .withWatermark("event_time", "2 minutes")
      .groupBy(window(col("event_time"), "1 minute"))
      .count()

    val q1 = byMinute.writeStream
      .format("console")
      .outputMode("update")
      .option("truncate", "false") // 不截断长字符串，窗口列才能看全
      .option("numRows", "20")
      .option("checkpointLocation", s"$CKPT/stat-minute")
      .start()

    // ---- 3.2 报警种类分布（TEMP 多少条、HUM 多少条）----
    val byType = alarms
      .withWatermark("event_time", "2 minutes")
      .groupBy(col("alarm_type"))
      .count()

    val q2 = byType.writeStream
      .format("console")
      .outputMode("update")
      .option("truncate", "false")
      .option("checkpointLocation", s"$CKPT/stat-type")
      .start()

    // ---- 3.3 各传感器累计报警次数 ----
    val byDevice = alarms
      .withWatermark("event_time", "2 minutes")
      .groupBy(col("device_id"))
      .count()

    val q3 = byDevice.writeStream
      .format("console")
      .outputMode("update")
      .option("truncate", "false")
      .option("checkpointLocation", s"$CKPT/stat-device")
      .start()

    println("=====================================")
    println(" 三个统计查询已启动，Ctrl+C 停止")
    println("=====================================")

    /**
     * 阻塞主线程，直到任意一个查询结束（出错或被 stop）。
     * 如果不写这一行，main 方法执行完就会退出，
     * 而后台的流查询线程是 daemon 线程，会跟着 JVM 一起结束，程序看起来"启动完就没了"。
     */
    spark.streams.awaitAnyTermination()
  }

  // ==================== 五、工具方法 ====================

  /**
   * 把一行 Row 绑定到 alarm 表的插入语句上
   *
   * 抽成独立方法是为了让 foreachBatch 里的代码短一点，
   * 而且这个「列顺序 ↔ 占位符序号」的对应关系集中在一处，改表结构时不容易漏。
   */
  private def bindAlarm(ps: PreparedStatement, r: Row): Unit = {
    ps.setString(1, r.getAs[String]("device_id"))
    ps.setString(2, r.getAs[String]("alarm_type"))
    ps.setBigDecimal(3, BigDecimal(r.getAs[Double]("metric_value")).bigDecimal)
    ps.setBigDecimal(4, BigDecimal(r.getAs[Double]("threshold")).bigDecimal)
    ps.setTimestamp(5, r.getAs[java.sql.Timestamp]("event_time"))
    ps.setString(6, r.getAs[String]("alarm_level"))
    ps.addBatch()
  }

  /**
   * 把一条报警转成后端约定的 JSON
   *
   * 字段名用驼峰（deviceId / alarmType ...），因为后端 AlarmVO 是驼峰，
   * Jackson 反序列化时按字段名匹配，写成下划线会解析出 null。
   * id 给 null：Redis 里的记录不依赖数据库自增主键，前端也不需要。
   * 时间在这里就格式化成字符串，避免后端再处理时区。
   */
  private def alarmJson(r: Row): String = {
    val deviceId = r.getAs[String]("device_id")
    val alarmType = r.getAs[String]("alarm_type")
    val value = r.getAs[Double]("metric_value")
    val threshold = r.getAs[Double]("threshold")
    val level = r.getAs[String]("alarm_level")
    // Row 里的时间戳是 java.sql.Timestamp，转成 LocalDateTime 才能用 DateTimeFormatter
    val time = r.getAs[java.sql.Timestamp]("event_time").toLocalDateTime.format(FMT)
    s"""{"id":null,"deviceId":"$deviceId","alarmType":"$alarmType","metricValue":$value,"threshold":$threshold,"eventTime":"$time","alarmLevel":"$level"}"""
  }

  /**
   * 借一个 MySQL 连接出来，用完自动关
   *
   * 泛型 + 函数作为参数，是 Scala 里最常见的资源管理写法：
   *   withConnection { conn => ... }   // 花括号里随便用 conn，方法结束时自动 close
   * 等价于 Java 的 try-with-resources，但不用每处都写 try/finally。
   *
   * Class.forName 显式加载驱动：在 spark-submit 环境下，JDBC 驱动的自动发现
   * 有时会失效（SPI 文件被 shade 插件打乱），显式加载最稳。
   */
  private def withConnection[T](f: Connection => T): T = {
    Class.forName("com.mysql.cj.jdbc.Driver")
    val conn = DriverManager.getConnection(MYSQL_URL, MYSQL_USER, MYSQL_PASS)
    try f(conn) finally conn.close()
  }
}
