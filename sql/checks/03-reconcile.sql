-- ============================================================
-- 三方对账：页面数字必须同时对上这三条 SQL
-- 用法：把 @d 换成要检查的日期，例如 '2026-10-27'
-- 三条结果必须完全相等；不相等就说明 Spark 的写入有 bug
-- ============================================================
USE iot_alarm;
SET @d = '2026-10-27';

-- [1] 总量对账：读数标志位之和 == 报警条目数 == 分钟聚合之和
SELECT
  (SELECT IFNULL(SUM(temp_alarm + hum_alarm), 0) FROM sensor_reading
     WHERE event_time >= @d AND event_time < DATE_ADD(@d, INTERVAL 1 DAY)) AS by_reading_flags,
  (SELECT COUNT(*) FROM alarm_item
     WHERE event_time >= @d AND event_time < DATE_ADD(@d, INTERVAL 1 DAY)) AS by_alarm_item,
  (SELECT IFNULL(SUM(total_cnt), 0) FROM alarm_minute_stat
     WHERE minute_start >= @d AND minute_start < DATE_ADD(@d, INTERVAL 1 DAY)) AS by_minute_stat;

-- [2] 分钟对账：按分钟聚合的结果，与 minute_stat 逐行比对
--     返回的行就是不一致的地方，空结果 = 全部对上了
SELECT a.minute_start, a.device_id,
       a.temp_cnt AS item_temp, IFNULL(s.temp_cnt, 0) AS stat_temp,
       a.hum_cnt  AS item_hum,  IFNULL(s.hum_cnt, 0)  AS stat_hum
FROM (
  SELECT minute_start, device_id,
         SUM(alarm_type = 'TEMP') AS temp_cnt,
         SUM(alarm_type = 'HUM')  AS hum_cnt
  FROM alarm_item
  WHERE event_time >= @d AND event_time < DATE_ADD(@d, INTERVAL 1 DAY)
  GROUP BY minute_start, device_id
) a
LEFT JOIN alarm_minute_stat s
       ON s.minute_start = a.minute_start AND s.device_id = a.device_id
WHERE a.temp_cnt <> IFNULL(s.temp_cnt, -1)
   OR a.hum_cnt  <> IFNULL(s.hum_cnt, -1)
ORDER BY a.minute_start, a.device_id
LIMIT 50;

-- [3] 传感器维度对账：报警里出现但 sensor 表里没有的设备
SELECT DISTINCT a.device_id
FROM alarm_item a
LEFT JOIN sensor s ON s.code = a.device_id
WHERE s.id IS NULL;

-- [4] 今日各传感器报警次数（大屏排行榜应与此一致）
SELECT device_id,
       SUM(alarm_type = 'TEMP') AS temp_cnt,
       SUM(alarm_type = 'HUM')  AS hum_cnt,
       COUNT(*)                 AS total_cnt
FROM alarm_item
WHERE event_time >= @d AND event_time < DATE_ADD(@d, INTERVAL 1 DAY)
GROUP BY device_id
ORDER BY total_cnt DESC;
