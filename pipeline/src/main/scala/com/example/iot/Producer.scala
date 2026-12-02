package com.example.iot

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Properties

import org.apache.kafka.clients.producer.{KafkaProducer, ProducerConfig, ProducerRecord}
import org.apache.kafka.common.serialization.StringSerializer

/**
 * 传感器数据模拟器（Kafka 生产者）
 *
 * ────────────────────────────────────────────────────────────────
 * 这个类只做三件事：造数据 → 拼 JSON → 发到 Kafka。它不连数据库、不判断阈值，
 * 阈值判定是 StreamingApp 的职责。这样分工的理由：
 *   1. 生产者可以脱离整套系统单独跑，方便验证 Kafka 通不通
 *   2. 换数据源（真实传感器 / 回放历史）时，只需要替换这一个类
 * ────────────────────────────────────────────────────────────────
 *
 * 运行方式：
 *   java -cp target/iot-pipeline-0.1.0.jar com.example.iot.Producer
 *   java -cp ... com.example.iot.Producer broker:9092 topic_name   // 自定义
 *
 * 每秒发一条，十台设备轮流出数，Ctrl+C 停止。
 */
object Producer {

  // ---------------- 连接配置 ----------------
  // 用 val 定义常量，避免魔法数字散落在代码里
  private val BROKER_DEFAULT = "localhost:9092"
  private val TOPIC_DEFAULT = "iot_msg"

  // ---------------- 造数参数 ----------------
  /** 设备数量：sensor_001 ~ sensor_010 */
  private val DEVICE_COUNT = 10

  /** 发送间隔（毫秒）：1000 毫秒 = 每秒一条，符合题目「每秒一条」的要求 */
  private val INTERVAL_MS = 1000L

  /**
   * 温度区间 [20, 50)、湿度区间 [20, 90)
   *
   * 为什么这样取：报警阈值是「温度 > 30 / 湿度 > 60」，
   * 如果区间上限低于阈值，就永远不会报警；如果下限就高于阈值，就永远在报警。
   * 现在这个区间能保证大约一半的数据会触发报警，便于观察效果。
   */
  private val TEMP_MIN = 20.0
  private val TEMP_RANGE = 30.0 // 20 + [0,30) = [20,50)
  private val HUM_MIN = 20.0
  private val HUM_RANGE = 70.0 // 20 + [0,70) = [20,90)

  /**
   * 时间格式：yyyy-MM-dd HH:mm:ss
   *
   * 注意几个字母的含义，写错会得到诡异的结果：
   *   yyyy 年    MM 月（大写）   dd 日（小写）
   *   HH 24 小时制（大写），hh 是 12 小时制
   *   mm 分（小写）  ss 秒（小写）
   * 我们的 MySQL 表是 datetime 类型，Spark 里用 to_timestamp 按这个格式解析，
   * 所以生产端和消费端必须严格一致。
   */
  private val FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

  /**
   * 随机数生成器
   *
   * 放在 object 里全局共用一个实例，而不是每次 new 一个：
   * Scala 的 Random 内部用的是 java.util.Random，重复 new 且时间间隔很近时，
   * 种子可能相同，导致出来的随机数成串重复。
   */
  private val RND = new scala.util.Random()

  /**
   * 程序入口
   *
   * @param args args(0)=broker 地址（默认 localhost:9092），args(1)=topic 名（默认 iot_msg）
   */
  def main(args: Array[String]): Unit = {
    val broker = if (args.length > 0) args(0) else BROKER_DEFAULT
    val topic = if (args.length > 1) args(1) else TOPIC_DEFAULT

    // ---------------- 构造 Kafka 生产者 ----------------
    // Kafka 客户端用 Properties（键值对）配置，和 JDBC 的 url/username 是同一类东西
    val props = new Properties()

    // broker 地址：生产者靠它找到集群；集群内有多个 broker 时可以直接写一个，客户端会自动发现其他节点
    props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, broker)

    // key / value 的序列化器：Kafka 只认字节数组，发对象必须先序列化成字符串
    props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, classOf[StringSerializer].getName)
    props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, classOf[StringSerializer].getName)

    // acks=all：要求所有 ISR 副本都确认才算成功，最安全（单机单副本时等价于 1）
    props.put(ProducerConfig.ACKS_CONFIG, "all")

    // 发送失败自动重试 3 次，网络抖动时不至于丢数据
    props.put(ProducerConfig.RETRIES_CONFIG, "3")

    // linger.ms=0：不攒批，来一条发一条。默认值会等几毫秒攒批，本场景对延迟敏感，不需要
    props.put(ProducerConfig.LINGER_MS_CONFIG, "0")

    // 泛型 [String, String] 对应上面配置的两个 StringSerializer
    val producer = new KafkaProducer[String, String](props)

    /**
     * 关闭钩子
     *
     * Ctrl+C 时 JVM 会先执行这里再退出。不关的话，broker 端会留一批「半开连接」，
     * 要等 session.timeout 才会被清理，期间看日志会以为生产者还活着。
     * 用 addShutdownHook 是为了覆盖「用户按 Ctrl+C」这条路径；
     * finally 里的 close 覆盖「正常结束 / 异常退出」那条路径，两者互补。
     */
    sys.addShutdownHook {
      producer.close()
      println("\n[producer] 已关闭")
    }

    println(s"[producer] broker=$broker topic=$topic")
    println("[producer] 每秒一条，Ctrl+C 停止\n")

    var i = 0L
    try {
      // while(true) 是无限循环，靠 Ctrl+C 中断；这是常驻程序的常见写法
      while (true) {
        // 设备编号：i % 10 让十台设备轮流出现（0..9 → 1..10），
        // "%03d" 补足三位，得到 sensor_001 这种格式，和后端/数据库里的 device_id 对齐
        val deviceId = "sensor_%03d".format((i % DEVICE_COUNT) + 1)

        // 生成读数：MIN + nextDouble() * RANGE，nextDouble 返回 [0,1)，所以结果落在 [MIN, MIN+RANGE)
        val temperature = round1(TEMP_MIN + RND.nextDouble() * TEMP_RANGE)
        val humidity = round1(HUM_MIN + RND.nextDouble() * HUM_RANGE)

        // 取当前本地时间并格式化，精确到秒
        val timestamp = LocalDateTime.now().format(FMT)

        /**
         * 拼 JSON
         *
         * s"""...""" 是 Scala 的「插值字符串 + 三引号」：
         *   s 前缀   → 允许 $变量 直接嵌入
         *   三引号   → 里面的 " 不需要转义，写 JSON 特别方便
         * 数值字段不加引号（$temperature 输出 31.7），字符串字段加引号，这样拼出来就是合法 JSON。
         * 因为内容里没有引号、花括号等需要转义的字符，所以不用引入 Jackson。
         */
        val json =
          s"""{"device_id":"$deviceId","temperature":$temperature,"humidity":$humidity,"timestamp":"$timestamp"}"""

        /**
         * 先打印再发送，顺序很关键：
         * producer.send() 在没有 broker 时会阻塞在「获取元数据」上（默认最多 60 秒），
         * 如果先 send 再 println，没有 Kafka 时你什么都看不到，会误以为程序没跑。
         */
        println(f"[$i%6d] $json")

        // 真正发送。key 用 deviceId —— 相同 key 会进同一个分区，保证同一台设备的数据有序
        producer.send(new ProducerRecord[String, String](topic, deviceId, json))

        i += 1
        Thread.sleep(INTERVAL_MS) // 控制节奏：sleep 1 秒 = 每秒一条
      }
    } finally {
      // flush 把缓冲区里没发出去的消息推完，再 close 释放连接
      producer.flush()
      producer.close()
    }
  }

  /**
   * 保留一位小数
   *
   * 做法：先乘 10（31.6666 → 316.666），四舍五入取整（317），再除 10.0（31.7）。
   * 之所以不用 String.format("%.1f")，是因为那返回字符串，
   * 而我们希望 JSON 里是数字类型（31.7）而不是字符串（"31.7"）。
   */
  private def round1(v: Double): Double = math.round(v * 10) / 10.0
}
