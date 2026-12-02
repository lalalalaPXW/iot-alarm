# 温湿度监控与告警系统

Kafka + Spark Structured Streaming + MySQL + Redis + Spring Boot + Vue 3。

十台温湿度传感器每秒上报一次读数，Spark 按阈值判定报警，报警同时写入 MySQL（历史）和 Redis（最新），
网页端通过 SSE 实时接收，并提供设备状态管理、报警处置、审计日志、日报生成和自然语言问答。

![大屏](shots/02-dashboard.png)

## 目录

```
iot-alarm/
├── pipeline/         数据链路（Scala）
│   ├── src/main/scala/com/example/iot/Producer.scala      Kafka 生产者
│   ├── src/main/scala/com/example/iot/StreamingApp.scala  Spark 流处理
│   └── pom.xml
├── server/           后端（Spring Boot 3.2.5）
│   └── src/main/java/com/example/iot/
│       ├── controller/    接口
│       ├── service/       业务
│       ├── task/          定时推送
│       ├── interceptor/   登录校验
│       └── config/        配置
├── frontend/         前端（Vue 3 + Vite）
│   └── src/
│       ├── pages/         页面
│       ├── components/    组件与图表
│       ├── api/           接口封装
│       ├── stores/        用户状态
│       └── router/        路由与权限
├── sql/              建表与种子数据
├── docs/             接口文档、架构说明、数据契约
├── shots/            运行截图
└── docker-compose.yml
```

## 环境

| 组件 | 版本 |
| --- | --- |
| JDK | 17 |
| Spring Boot | 3.2.5 |
| MyBatis-Plus | 3.5.14 |
| MySQL | 8.0 |
| Kafka | 3.7（KRaft） |
| Redis | 7 |
| Spark | 3.5.9（Scala 2.12） |
| Node.js | 18+ |
| Vue | 3.5 |

## 启动

### 1. 中间件

```bash
docker compose up -d
```

MySQL 使用本机安装的 8.0，端口 3306，账号 root / 123456，库名 taha。

### 2. 建表

```bash
mysql -uroot -p123456 taha < sql/01-schema.sql
mysql -uroot -p123456 taha < sql/06-dispose.sql
mysql -uroot -p123456 taha < sql/08-report.sql
mysql -uroot -p123456 taha < sql/02-seed.sql
```

### 3. 数据链路

```bash
cd pipeline
mvn clean package

# 终端 A：发送数据
java -cp target/iot-pipeline-0.1.0.jar com.example.iot.Producer

# 终端 B：流处理
spark-submit --class com.example.iot.StreamingApp --master "local[2]" target/iot-pipeline-0.1.0.jar
```

Windows 需要设置 `HADOOP_HOME`，否则写 checkpoint 可能报错。

### 4. 后端与前端

前端产物需要复制到后端静态目录：

```bash
cd frontend
pnpm install
pnpm build
```

把 `frontend/dist/*` 复制到 `server/src/main/resources/static/`，然后：

```bash
cd server
./mvnw spring-boot:run
```

浏览器打开 http://127.0.0.1:8080 。

AI 问答需要配置 `server/src/main/resources/application.properties` 中的 `agent.api-key`，
留空不影响其它功能。

## 账号

| 用户名 | 密码 | 角色 |
| --- | --- | --- |
| admin | admin123 | 管理员 |
| viewer | viewer123 | 值班员 |

游客不登录可访问首屏和大屏。

## 权限

| 功能 | 游客 | 值班员 | 管理员 |
| --- | --- | --- | --- |
| 首屏、大屏 | 是 | 是 | 是 |
| AI 问答、报告查看 | 否 | 是 | 是 |
| 报警处置 | 否 | 是 | 是 |
| 生成报告 | 否 | 否 | 是 |
| 变更设备状态 | 否 | 否 | 是 |
| 审计日志 | 否 | 否 | 是 |

## 数据流

```
Producer（每秒一条 JSON）
    │
    ▼
Kafka topic iot_msg
    │
    ▼
Spark Structured Streaming
    ├── 全部读数   → MySQL taha.tah
    ├── 超阈值报警 → MySQL taha.alarm
    │                Redis iot:alarm:last（每台设备最新一条）
    │                Redis iot:alarm:feed（全局最新 50 条）
    └── 三个统计   → 控制台
```

消息格式：

```json
{"device_id":"sensor_007","temperature":42.3,"humidity":78.6,"timestamp":"2026-11-19 20:31:05"}
```

阈值：温度 > 30 为一般、> 40 为严重；湿度 > 60 为一般、> 75 为严重。
一条读数可能同时产生温度和湿度两条报警。

## 接口

完整说明见 [docs/api.md](docs/api.md)。响应统一为：

```json
{"code":0,"message":"ok","data":{},"traceId":null}
```

`code` 为 0 表示成功，业务错误同样是 HTTP 200，通过 `code` 区分。

## 界面

| 首屏 | 大屏 |
| --- | --- |
| ![](shots/01-hero.png) | ![](shots/02-dashboard.png) |

| AI 问答 | 分析报告 |
| --- | --- |
| ![](shots/03-agent.png) | ![](shots/04-reports.png) |

| 报警处置 | 设备管理 |
| --- | --- |
| ![](shots/05-alarms.png) | ![](shots/06-devices.png) |

| 审计日志 | 404 |
| --- | --- |
| ![](shots/07-audit.png) | ![](shots/08-404.png) |
