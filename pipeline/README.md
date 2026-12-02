# 数据链路（实验九 + 实验十一）

Kafka → Spark Structured Streaming → MySQL + Redis → Spring Boot → 大屏

```
Producer (Scala)          iot_msg          StreamingApp (Scala)
每秒一条 JSON    ──────►   Kafka   ──────►  Spark Structured Streaming
                                              │
                    ┌─────────────────────────┼──────────────────────┐
                    ▼                         ▼                      ▼
              tah（全部读数）           alarm（超阈值）        控制台三张统计表
              MySQL 历史               MySQL 历史
                                       + Redis 最新
```

## 跑起来（4 个终端）

```bash
# 0. Kafka + Redis（Docker Desktop 要开着）
cd projects/iot-alarm
docker compose up -d

# 1. 编译（首次会下载依赖，约 3 分钟）
cd pipeline
mvn -q clean package

# 2. 终端 A：造数据
java -cp target/iot-pipeline-0.1.0.jar com.example.iot.Producer

# 3. 终端 B：实时处理
spark-submit --class com.example.iot.StreamingApp --master "local[2]" target/iot-pipeline-0.1.0.jar

# 4. 终端 C：看图
java -jar D:\javawebstudyspace\iot-server\target\iot-server-0.0.1-SNAPSHOT.jar
#   浏览器打开 http://127.0.0.1:8080
```

## 写到哪里

| 目标 | 内容 | 语句 |
|---|---|---|
| MySQL `taha.tah` | **每一条**读数 | `INSERT IGNORE INTO tah (device_id,t_value,h_value,event_time)` |
| MySQL `taha.alarm` | 超阈值的报警 | `INSERT IGNORE INTO alarm (...,alarm_type,threshold,alarm_level)` |
| Redis `iot:alarm:last` | HASH：每台设备最新一条报警 | `HSET` |
| Redis `iot:alarm:feed` | LIST：全局最新 50 条 | `LPUSH` + `LTRIM 0 49` |

Redis 里的报警 JSON：

```json
{"id":null,"deviceId":"sensor_007","alarmType":"TEMP","metricValue":42.3,
 "threshold":30.0,"eventTime":"2026-11-19 00:01:30","alarmLevel":"CRITICAL"}
```

## 阈值

| 指标 | WARNING | CRITICAL |
|---|---|---|
| 温度 | `> 30` 且 `<= 40` | `> 40` |
| 湿度 | `> 60` 且 `<= 75` | `> 75` |

一条读数可能同时产生 TEMP 和 HUM 两条报警。

## 控制台输出

每批数据打印三张表：**每分钟报警次数**（窗口聚合）、**报警种类分布**、**各传感器累计报警**。

## 验证过的结果（2026-11-19）

```
tah   3 → 210 行
alarm 10 → 246 行（threshold 30.0 / 60.0，WARNING / CRITICAL 都对）
redis LLEN iot:alarm:feed = 50（上限生效）
redis HLEN iot:alarm:last = 10（十台设备各一条）
GET /api/overview  → alarmCount 198, criticalCount 100, messageCount 173
GET /api/alarms    → 实时返回新报警
```

## 踩过的坑

1. **`scala-maven-plugin` 4.8.2 在阿里云镜像上没有** → 用 4.9.2
2. **Spark 的 timestamp 是 `java.sql.Timestamp`，不是 `LocalDateTime`** → `getAs[LocalDateTime]` 会 ClassCastException，必须 `getAs[java.sql.Timestamp]`
3. **`foreachPartition` 的 lambda 参数要显式写类型** `(rows: Iterator[Row])`，否则被推断成 `Object`
4. **没有 Kafka 时 `producer.send()` 会阻塞在元数据获取** → 所以先 `println` 再 `send`，没 broker 也能看到数据
5. **Producer 停了，Spark 不报错但也不出数**（`startingOffsets=latest`，没有新消息就没有新批次）→ 排查时先看 topic 有没有在进数据
6. Windows 上要设 `HADOOP_HOME`（本机 `C:\Users\wpx39\dev\tools\hadoop`），否则 checkpoints 可能报 NativeIO

## 文件

```
pipeline/
├── pom.xml
└── src/main/scala/com/example/iot/
    ├── Producer.scala      造数据 → Kafka
    └── StreamingApp.scala  读 Kafka → MySQL + Redis + 控制台
```
