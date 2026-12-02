# 接口文档 v1.0

> 这是前后端之间唯一的契约。**先改文档，再改代码。**
> 数据库字段与本文档的对应关系见 `data-contract.md`（DB 用下划线，JSON 用驼峰）。

---

## 0. 通用约定

### 0.1 基础

| 项 | 值 |
|---|---|
| Base URL | 开发：`/api`（Vite proxy 转发到 8080）；生产：`/api` |
| 编码 | UTF-8 |
| 时间格式 | `yyyy-MM-dd HH:mm:ss`（如 `2026-10-27 10:32:15`） |
| 日期格式 | `yyyy-MM-dd` |
| 时区 | `Asia/Shanghai`，全链路不转换 |

### 0.2 统一响应体

```json
{
  "code": 0,
  "message": "ok",
  "data": null,
  "traceId": "9f2c1a"
}
```

| 字段 | 说明 |
|---|---|
| `code` | 0 = 成功；非 0 = 失败 |
| `message` | 给人看的提示，前端可直接 toast |
| `data` | 业务数据，失败时为 null |
| `traceId` | 排查用，和后端日志里的 traceId 一致 |

### 0.3 错误码

| HTTP | code | 含义 | 前端处理 |
|---|---|---|---|
| 200 | 0 | 成功 | — |
| 200 | 40001 | 参数校验失败 | toast message |
| 200 | 40101 | 用户名或密码错误 | toast |
| 200 | 40901 | 状态流转非法（如已停用的设备改维修状态） | toast |
| 200 | 42901 | 请求过于频繁（Agent 限流） | toast |
| 401 | 40100 | 未登录 / 会话过期 | 跳登录页 |
| 403 | 40300 | 无权限 | toast「无权限」 |
| 500 | 50000 | 服务器异常 | toast「服务异常」 |

> 说明：业务错误统一走 HTTP 200 + code，认证/授权由 Spring Security 直接返回 401/403。
> 这样前端拦截器只需要处理三类：`code != 0`、`401`、`403`。

### 0.4 分页

请求：`page`（从 1 开始）、`size`（默认 20，最大 200）

响应：

```json
{
  "list": [],
  "total": 3796,
  "page": 1,
  "size": 20
}
```

### 0.5 鉴权

- 登录成功后服务端写入 `HttpSession`，浏览器自动携带 `JSESSIONID` Cookie。
- 需要登录的接口，未登录返回 401。
- 需要管理员（ADMIN）的接口，游客或 VIEWER 返回 403。

---

## 1. 接口索引

> **路径以本表为准**（2026-11-17 与 `iot-server` 实际实现对齐）。
> 下表「状态」一列标出当前后端是否已实现；未实现的接口前端不要调用。

| # | 方法 | 路径 | 权限 | 用途 | 状态 |
|---|---|---|---|---|---|
| 1 | POST | `/api/auth/login` | 公开 | 登录 | ✅ |
| 2 | GET | `/api/auth/me` | 公开 | 当前用户（未登录 data 为 null） | ✅ |
| 3 | POST | `/api/auth/logout` | 公开 | 登出（清 session） | ✅ |
| 4 | GET | `/api/overview` | 公开 | 大屏顶部 KPI | ✅ |
| 5 | GET | `/api/alarms?page=&size=` | 公开 | 报警明细分页 | ✅ |
| 5.1 | GET | `/api/alarms/latest?limit=` | 公开 | **最新 N 条（优先 Redis，退回 MySQL）** | ✅ |
| 6 | POST | `/api/alarms/ack` | VIEWER/ADMIN | 报警处置 | ✅ |
| 7 | GET | `/api/stats/minute` | 公开 | 每分钟报警次数 | ✅ |
| 8 | GET | `/api/stats/sensor` | 公开 | 按设备聚合（排行） | ✅ |
| 9 | GET | `/api/device/list` | 公开 | 设备清单 + 最新读数 | ✅ |
| 10 | POST | `/api/device/{deviceId}/status` | ADMIN | 变更设备状态 | ✅ |
| 11 | GET | `/api/audit?page=&size=` | ADMIN | 审计日志分页 | ✅ |
| 12 | GET | `/api/sse/stream` | 公开 | SSE：连上先推 snapshot，之后 alarm / status / heartbeat | ✅ |
| 13 | POST | `/api/agent/chat` | VIEWER/ADMIN | Agent 问答 | ✅ |
| 14 | GET | `/api/reports?page=&size=` | VIEWER/ADMIN | 报告列表 | ✅ |
| 15 | GET | `/api/reports/{id}` | VIEWER/ADMIN | 报告详情 | ✅ |
| 16 | POST | `/api/reports/generate?date=&type=` | ADMIN | 生成报告（模板版，先取数再填文） | ✅ |
| 17 | GET | `/api/health` | 公开 | 健康检查 | ⬜ 未实现 |
| 18 | GET | `/api/ping` | 公开 | 开发探针 | ✅ |

### 1.1 与设计稿的已知差异（前端已按左列适配）

| 项 | 早期设计 | **当前实现** |
|---|---|---|
| 设备清单 | `GET /api/sensors` | `GET /api/device/list`，字段用 `deviceId`（不是 `code`） |
| 设备状态变更 | `PUT /api/sensors/{code}/status`，请求 `{toStatus, reason}` | `POST /api/device/{deviceId}/status`，请求 `{status, reason}` |
| 报警级别字段 | `level` | **`alarmLevel`** |
| 审计用户字段 | `username` | **`sysName`**；且**没有 `action` 字段**（用 `targetType + fromValue→toValue` 表达） |
| 最新报警 | `GET /api/alarms/latest` | **已实现**：优先读 Redis `iot:alarm:feed`，Redis 不可用自动退回 MySQL（退回时带 `id`，Redis 版本 `id` 为 null） |
| 报警筛选 | 支持 `deviceId/type/level/from/to` | **暂未实现**，只支持 `page/size` |
| SSE | `GET /api/sse/alarms`，推单条 + snapshot + heartbeat | `GET /api/sse/stream`；`alarm` 推**数组**（前端拆开逐条处理）；**snapshot / status / heartbeat 均已实现** |
| Agent | 请求 `{sessionId, question}`，返回 `toolCalls` + `chart` | 请求 **`{message}`**，返回 **`{answer, sources: string[]}`**（`sources` 每条形如 `工具名 {参数}`）；**已加限流：每用户 10 次/分钟，超出返回 42901** |

---

## 2. 认证

### 2.1 登录

`POST /api/auth/login` · 公开

请求：

```json
{ "username": "admin", "password": "admin123" }
```

响应：

```json
{
  "code": 0,
  "message": "ok",
  "data": { "id": 1, "username": "admin", "role": "ADMIN" },
  "traceId": "a1b2c3"
}
```

失败：`40101 用户名或密码错误`。

> 实现提示：Controller 调 `AuthenticationManager.authenticate()`，成功后把 `SecurityContext` 存入 session。
> 不需要返回 token，浏览器靠 Cookie。

### 2.2 登出

`POST /api/auth/logout` · 登录

响应 `data: null`。实现：`session.invalidate()` + 清 `SecurityContext`。

### 2.3 当前用户

`GET /api/auth/me` · 公开

已登录：

```json
{ "code": 0, "data": { "id": 1, "username": "admin", "role": "ADMIN" }, "traceId": "..." }
```

未登录：`data: null`（**不要返回 401**，前端用它判断登录态）。

---

## 3. 大屏

### 3.1 概览

`GET /api/overview?date=2026-10-27` · 公开

| 参数 | 必填 | 说明 |
|---|---|---|
| `date` | 否 | 默认今天 |

响应 `data`：

```json
{
  "date": "2026-10-27",
  "alarmCount": 3796,
  "tempCount": 1992,
  "humCount": 1804,
  "criticalCount": 649,
  "alarmingSensors": 2,
  "repairingSensors": 1,
  "activeSensors": 9,
  "messageCount": 86400,
  "alarmRate": 4.34
}
```

| 字段 | 口径 |
|---|---|
| `alarmCount` | 当天报警条目数（= tempCount + humCount） |
| `criticalCount` | 其中 level=CRITICAL 的条数 |
| `alarmingSensors` | 当前处于报警状态、且状态为 RUNNING 的传感器数 |
| `repairingSensors` | 状态为 PENDING_REPAIR 或 REPAIRING 的传感器数 |
| `activeSensors` | 状态为 RUNNING 或 REPAIRED 的传感器数 |
| `alarmRate` | `messageCount > 0 ? round(alarmMessageCount / messageCount * 100, 2) : 0`<br>其中 `alarmMessageCount` = **至少触发一条报警的报文数**（`COUNT(DISTINCT device_id, event_time)`），不是报警条目数 |

> `messageCount` 来自 `sensor_reading` 当天行数；`alarmingSensors` 是**状态**，不是当天的统计。

### 3.2 报警明细分页

`GET /api/alarms` · 公开

| 参数 | 必填 | 说明 |
|---|---|---|
| `deviceId` | 否 | 精确匹配 |
| `type` | 否 | `TEMP` / `HUM` |
| `level` | 否 | `WARNING` / `CRITICAL` |
| `from` / `to` | 否 | `yyyy-MM-dd HH:mm:ss`，默认今天 00:00:00 ~ 23:59:59 |
| `page` / `size` | 否 | 默认 1 / 20 |

响应 `data`：

```json
{
  "list": [
    {
      "id": 10231,
      "deviceId": "sensor_007",
      "deviceName": "温湿度传感器 07",
      "alarmType": "TEMP",
      "metricValue": 42.3,
      "threshold": 30.0,
      "level": "CRITICAL",
      "eventTime": "2026-10-27 10:32:15",
      "ackStatus": "ACKED",
      "ackBy": "admin",
      "ackNote": "已联系运维",
      "ackAt": "2026-10-27 10:35:00"
    }
  ],
  "total": 3796,
  "page": 1,
  "size": 20
}
```

> `ackStatus` 取值 `NONE` / `ACKED` / `PROCESSING` / `CLOSED`，来自 `alarm_ack` 左连接，无记录时为 `NONE`。

### 3.3 最新报警

`GET /api/alarms/latest?limit=20` · 公开

响应 `data`：上面 `list` 的同结构数组（无分页）。默认 `limit=20`，最大 100。

### 3.4 每分钟报警次数

`GET /api/stats/minute?from=&to=` · 公开

| 参数 | 必填 | 说明 |
|---|---|---|
| `from` / `to` | 否 | 默认最近 60 分钟 |

响应 `data`（按时间升序，缺失的分钟补 0）：

```json
[
  { "minute": "10:30", "tempCnt": 1, "humCnt": 0, "totalCnt": 1 },
  { "minute": "10:31", "tempCnt": 3, "humCnt": 2, "totalCnt": 5 },
  { "minute": "10:32", "tempCnt": 7, "humCnt": 4, "totalCnt": 11 }
]
```

> `minute` 只返回 `HH:mm`，前端直接当 X 轴。

### 3.5 按传感器聚合

`GET /api/stats/sensor?date=2026-10-27` · 公开

响应 `data`（按 total 降序，**包含 0 报警的传感器**）：

```json
[
  {
    "deviceId": "sensor_007",
    "deviceName": "温湿度传感器 07",
    "location": "电池间 北墙",
    "status": "REPAIRING",
    "tempCnt": 812,
    "humCnt": 436,
    "totalCnt": 1248
  }
]
```

---

## 4. 传感器

### 4.1 清单

`GET /api/sensors` · 公开

响应 `data`：

```json
[
  {
    "code": "sensor_007",
    "name": "温湿度传感器 07",
    "location": "电池间 北墙",
    "status": "REPAIRING",
    "statusReason": "温度持续超过 40℃",
    "statusChangedAt": "2026-10-27 10:40:00",
    "temperature": 42.3,
    "humidity": 78.6,
    "lastEventTime": "2026-10-27 10:32:15",
    "alarming": true
  }
]
```

> `temperature` / `humidity` / `lastEventTime` 取该设备最新一条 `sensor_reading`；没有数据时为 null。
> `alarming` = 最新读数超阈值（`>30.0` 或 `>60.0`）**且** status 为 `RUNNING`。

### 4.2 变更状态

`PUT /api/sensors/{code}/status` · **ADMIN**

请求：

```json
{ "toStatus": "PENDING_REPAIR", "reason": "温度持续超过 40℃，疑似散热故障" }
```

| 字段 | 必填 | 校验 |
|---|---|---|
| `toStatus` | 是 | 必须是合法目标状态 |
| `reason` | 是 | 2~200 字 |

**合法流转**（其余一律 40901）：

| from | to |
|---|---|
| RUNNING | PENDING_REPAIR, DISABLED |
| PENDING_REPAIR | REPAIRING, DISABLED |
| REPAIRING | REPAIRED, DISABLED |
| REPAIRED | RUNNING, DISABLED |
| DISABLED | RUNNING |

响应 `data`：变更后的传感器对象（同 4.1 单条）。

副作用（必须实现）：
1. 更新 `sensor.status / status_reason / status_changed_at`
2. 写 `sys_audit_log`：`action=SENSOR_STATUS_CHANGE, target_type=SENSOR, target_id=code, from_value, to_value, reason`
3. 通过 SSE 广播一条 `status` 事件

### 4.3 状态变更历史

`GET /api/sensors/{code}/logs?limit=20` · 公开

响应 `data`：

```json
[
  {
    "fromValue": "RUNNING",
    "toValue": "PENDING_REPAIR",
    "reason": "温度持续超过 40℃",
    "operator": "admin",
    "createdAt": "2026-10-27 10:40:00"
  }
]
```

> 数据来源：`sys_audit_log` 中 `target_type='SENSOR' AND target_id=code`。

---

## 5. 告警处置

### 5.1 提交处置

`POST /api/alarms/ack` · VIEWER / ADMIN

请求：

```json
{
  "deviceId": "sensor_007",
  "alarmType": "TEMP",
  "eventTime": "2026-10-27 10:32:15",
  "status": "ACKED",
  "note": "已联系运维，等待现场确认"
}
```

| 字段 | 必填 | 说明 |
|---|---|---|
| `deviceId` / `alarmType` / `eventTime` | 是 | 联合定位一条报警 |
| `status` | 是 | `ACKED` / `PROCESSING` / `CLOSED` |
| `note` | 否 | ≤ 200 字 |

响应 `data: null`。

副作用：
1. `alarm_ack` 按 `(device_id, alarm_type, event_time)` upsert
2. 写审计日志 `action=ALARM_ACK`

---

## 6. 审计

### 6.1 分页查询

`GET /api/audit?action=&page=1&size=20` · **ADMIN**

| 参数 | 必填 | 说明 |
|---|---|---|
| `action` | 否 | 如 `SENSOR_STATUS_CHANGE` |
| `page` / `size` | 否 | 默认 1 / 20 |

响应 `data`：

```json
{
  "list": [
    {
      "id": 501,
      "username": "admin",
      "action": "SENSOR_STATUS_CHANGE",
      "targetType": "SENSOR",
      "targetId": "sensor_007",
      "fromValue": "RUNNING",
      "toValue": "PENDING_REPAIR",
      "reason": "温度持续超过 40℃",
      "ip": "127.0.0.1",
      "createdAt": "2026-10-27 10:40:00"
    }
  ],
  "total": 23,
  "page": 1,
  "size": 20
}
```

---

## 7. SSE 实时推送

`GET /api/sse/alarms` · 公开 · `Content-Type: text/event-stream`

连接建立后，**先推一条 `snapshot`**，之后推增量。

| event | data | 说明 |
|---|---|---|
| `snapshot` | `{"overview": {...}, "latest": [ ... ]}` | 连上立即推，用于刷新后补齐 |
| `alarm` | 单条报警对象（同 3.2 的 list 元素） | 新报警 |
| `status` | 传感器对象（同 4.1 单条） | 状态变更 |
| `heartbeat` | `{"t": 1761580336000}` | 每 20 秒一次，防代理断连 |

实现要点：
- 服务端维护 `CopyOnWriteArrayList<SseEmitter>`，连接/断开时增删
- 订阅 Redis 频道 `iot:alarm:channel`，收到消息转给所有 emitter
- emitter 超时设为 0（不超时）或 30 分钟，并在 `onCompletion/onTimeout` 里移除
- 必须发心跳，否则 Nginx/浏览器会断

前端要点：
- `new EventSource('/api/sse/alarms')`，监听 `snapshot` / `alarm` / `status`
- `onerror` 时浏览器会自动重连，但你**要手动重新拉一次概览**（因为断线期间可能漏了数据）

---

## 8. Agent

### 8.1 一次性问答（P1，先做这个）

`POST /api/agent/chat` · VIEWER / ADMIN

请求：

```json
{
  "sessionId": "u1-1761580336000",
  "question": "今天哪台传感器最不正常？"
}
```

响应 `data`：

```json
{
  "sessionId": "u1-1761580336000",
  "answer": "sensor_007 今天报警 1,248 次，是第二名的 1.4 倍，且从 10:26 起持续处于严重状态。\n\n数据来源：queryAlarmStats(2026-10-27)、listSensors()。",
  "toolCalls": [
    { "name": "queryAlarmStats", "args": { "from": "2026-10-27 00:00:00", "to": "2026-10-27 23:59:59", "groupBy": "sensor" }, "costMs": 42 },
    { "name": "listSensors", "args": {}, "costMs": 8 }
  ],
  "chart": {
    "type": "bar",
    "title": "今日各传感器报警次数",
    "xAxis": ["sensor_007", "sensor_003"],
    "series": [{ "name": "报警次数", "data": [1248, 862] }]
  }
}
```

> `chart` 可为 null。前端拿到后直接喂给 ECharts。
> `toolCalls` 用于前端展示“它查了什么”，是可审计性的体现。

错误：`42901` 超出频率限制（默认 10 次/分钟）。

### 8.2 流式问答（P2，可选）

`GET /api/agent/chat/stream?sessionId=&q=` · VIEWER / ADMIN · `text/event-stream`

| event | data |
|---|---|
| `token` | `{"text": "sensor_007"}` 逐步追加 |
| `tool` | 工具调用信息 |
| `done` | `{"answer": "...", "chart": {...}}` |
| `error` | `{"message": "..."}` |

> 用 GET 是因为 `EventSource` 只支持 GET。问题太长时改成 POST + fetch 流式读取。

---

## 9. 报告

### 9.1 列表

`GET /api/reports?page=1&size=10` · VIEWER / ADMIN

响应 `data.list` 元素：

```json
{
  "id": 12,
  "reportDate": "2026-10-27",
  "type": "DAILY",
  "title": "2026-10-27 告警日报",
  "generator": "AI",
  "createdAt": "2026-10-28 08:00:12"
}
```

### 9.2 详情

`GET /api/reports/{id}` · VIEWER / ADMIN

响应 `data`：

```json
{
  "id": 12,
  "reportDate": "2026-10-27",
  "type": "DAILY",
  "title": "2026-10-27 告警日报",
  "generator": "AI",
  "summary": { "alarmCount": 3796, "criticalCount": 649, "alarmingSensors": 2 },
  "sections": [
    { "key": "top", "title": "报警最多的传感器", "data": [ { "deviceId": "sensor_007", "totalCnt": 1248 } ] },
    { "key": "critical", "title": "严重告警", "data": [] },
    { "key": "repair", "title": "维修与处置", "data": [] },
    { "key": "trend", "title": "24 小时趋势", "data": [ { "minute": "10:32", "totalCnt": 11 } ] }
  ],
  "narrative": "今日共发生报警 3,796 次……",
  "createdBy": "admin",
  "createdAt": "2026-10-28 08:00:12"
}
```

### 9.3 生成

`POST /api/reports/generate` · **ADMIN**

请求：

```json
{ "date": "2026-10-27", "type": "MANUAL", "useAi": true }
```

响应 `data`：报告详情（同 9.2）。

规则：
- `(reportDate, type)` 唯一，重复生成则覆盖
- `useAi=false` 时走模板生成，**保证 LLM 不可用也能出报告**
- 同一日期一分钟内最多生成 1 次（防刷）

---

## 10. 健康检查

`GET /api/health` · 公开

```json
{
  "code": 0,
  "data": {
    "status": "UP",
    "mysql": "UP",
    "redis": "UP",
    "kafkaLag": 0,
    "dataDelaySeconds": 1,
    "serverTime": "2026-10-27 10:32:16"
  },
  "traceId": "..."
}
```

> `dataDelaySeconds` = 当前时间 − 最新一条 `alarm_item` 的 `event_time`（秒）。
> 前端大屏可以显示“数据延迟 1s”，这比任何文字都让人放心。

---

## 11. 开发探针

### 11.1 Ping

`GET /api/ping` · 公开

| 项 | 值 |
|---|---|
| 用途 | 确认服务启动、端口通、JSON 能正常返回 |
| 参数 | 无 |
| 何时下线 | 不需要下线，但正式环境可关 |

响应：

```json
{
  "ok": true,
  "serverTime": "2026-11-11 23:20:15"
}
```

| 字段 | 说明 |
|---|---|
| `ok` | 固定 `true`。能返回就说明服务活着 |
| `serverTime` | 服务器当前时间，格式 `yyyy-MM-dd HH:mm:ss` |

> **注意**：这个接口**故意不套统一响应体**（没有 code / message / data）。
> 它是最底层的探针，前端不拿它做业务判断。真正的业务接口一律走 `ApiResponse`。

**失败场景**：服务没起来 → 浏览器连接被拒绝（`ERR_CONNECTION_REFUSED`），不会有 JSON 返回。这就是它的诊断价值。

---

## 12. 变更记录

| 版本 | 日期 | 变更 |
|---|---|---|
| v1.0 | 2026-11-09 | 初版，20 个接口 |
