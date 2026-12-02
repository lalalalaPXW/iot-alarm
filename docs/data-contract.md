# 数据契约 v1.0

> 这份文档是「数据面（Spark）」和「服务面（Spring Boot）」之间的唯一约定。
> 任何一方要改表结构、Redis key、写入语义，**必须先改这份文档并通知另一方**。

---

## 一、表的所有权（最重要）

| 表 | 写方 | 服务面权限 |
|---|---|---|
| `sensor_reading` | **Spark** | 只读 |
| `alarm_item` | **Spark** | 只读 |
| `alarm_minute_stat` | **Spark** | 只读 |
| `sensor` | **后端** | 读写 |
| `sys_user` | **后端** | 读写 |
| `sys_audit_log` | **后端** | 读写 |
| `alarm_ack` | **后端** | 读写 |
| `report` | **后端** | 读写 |

**铁律**：服务面**不得** `UPDATE` / `DELETE` 前三张表；Spark **不得**写后五张表。

理由：Spark 是批式重放的写入方，如果后端同时改同一行，重放会把后端改的内容覆盖掉，且无法排查。

---

## 二、写入语义

### 2.1 `sensor_reading` —— 只追加，幂等

```sql
INSERT INTO sensor_reading
  (device_id, temperature, humidity, temp_alarm, hum_alarm, event_time)
VALUES (?, ?, ?, ?, ?, ?)
ON DUPLICATE KEY UPDATE
  temperature = VALUES(temperature),
  humidity    = VALUES(humidity),
  temp_alarm  = VALUES(temp_alarm),
  hum_alarm   = VALUES(hum_alarm);
```

- 幂等键：`uk_device_event (device_id, event_time)`
- 覆盖而不是累加 —— Spark 重启重放同一批数据，结果不变
- `temp_alarm` / `hum_alarm` 只用于对账，业务查询不要依赖它们

### 2.2 `alarm_item` —— 只追加，幂等

- 幂等键：`uk_alarm (device_id, alarm_type, event_time)`
- 重放时用 `INSERT IGNORE` 或 `ON DUPLICATE KEY UPDATE metric_value=VALUES(metric_value)`
- **不要**对这张表做计数累加，任何统计都用 `COUNT(*)`

### 2.3 `alarm_minute_stat` —— 覆盖写

```sql
INSERT INTO alarm_minute_stat (minute_start, device_id, temp_cnt, hum_cnt, total_cnt)
VALUES (?, ?, ?, ?, ?)
ON DUPLICATE KEY UPDATE
  temp_cnt  = VALUES(temp_cnt),
  hum_cnt   = VALUES(hum_cnt),
  total_cnt = VALUES(total_cnt);
```

- 幂等键：`uk_minute_device (minute_start, device_id)`
- **必须是覆盖**：写成 `temp_cnt = temp_cnt + VALUES(temp_cnt)` 会在重放时翻倍

---

## 三、Redis 的 key 与所有权

| Key | 类型 | 写方 | 读方 | TTL |
|---|---|---|---|---|
| `iot:alarm:latest:{deviceId}` | String(JSON) | Spark | 后端 | 24h |
| `iot:alarm:feed` | ZSET（score=epoch秒） | Spark | 后端 | 保留最近 200 条 |
| `iot:overview` | String(JSON) | 后端 | 后端 | 3s |
| `iot:alarm:channel` | Pub/Sub | Spark | 后端 | — |

**约定**：

- Spark 是"最新态"的唯一写方；后端只读（`iot:overview` 例外，那是后端自己的查询缓存）
- 后端通过订阅 `iot:alarm:channel` 获得增量，推给 SSE
- Redis 是**可重建的读模型**，MySQL 才是真相。Redis 被清空后，后端必须能从 MySQL 重建 `latest` 与 `feed`

### 消息体格式（Pub/Sub 与 `latest` 一致）

```json
{
  "deviceId": "sensor_007",
  "alarmType": "TEMP",
  "metricValue": 42.3,
  "threshold": 30.0,
  "level": "CRITICAL",
  "eventTime": "2026-10-27 10:32:15",
  "minuteStart": "2026-10-27 10:32:00"
}
```

时间格式固定 `yyyy-MM-dd HH:mm:ss`，时区 `Asia/Shanghai`。

---

## 四、口径（写入时必须遵守）

| 项 | 取值 |
|---|---|
| 温度阈值 | `> 30.0` 报警（等于不报） |
| 湿度阈值 | `> 60.0` 报警（等于不报） |
| 严重等级 | 温度 `> 40.0`；湿度 `> 75.0` |
| 计数 | 每条读数超阈值 = 1 条报警；同一报文两项都超 = 2 条 |
| 自然分钟 | `minute_start` = `event_time` 截断到分钟，如 `10:32:00` |
| 数值精度 | 1 位小数，入库即 `DECIMAL(4,1)`，判定与显示用同一个值 |

**边界映射**（等价于直接比较，写在这里是为了报告里能解释）：

```
29.9 → 29 → 不报
30.0 → 30 → 不报
30.4 → 31 → 报
31.8 → 31 → 报
```

---

## 五、对账（每次改完 Spark 必跑）

见 `sql/03-reconcile.sql`。三条必须相等：

```
SUM(sensor_reading.temp_alarm + hum_alarm)
  == COUNT(*) FROM alarm_item
  == SUM(alarm_minute_stat.total_cnt)
```

> 只在**已定稿**的时间范围内比；正在跑的那一分钟不参与。

---

## 六、版本

| 版本 | 日期 | 变更 |
|---|---|---|
| v1.0 | 2026-11-09 | 初版：8 张表、4 个 Redis key、三条写入语义 |
