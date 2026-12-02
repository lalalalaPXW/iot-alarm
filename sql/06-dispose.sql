-- ============================================================
-- 报警处置表
-- 一行 = 一条报警的当前处置状态
-- 处置过程的历史（ACKED → PROCESSING → CLOSED）写 audit 表
-- ============================================================
CREATE TABLE IF NOT EXISTS dispose (
  id                  BIGINT       PRIMARY KEY NOT NULL AUTO_INCREMENT COMMENT '主键Id',
  device_id           VARCHAR(20)  NOT NULL COMMENT '设备编号',
  alarm_type          VARCHAR(8)   NOT NULL COMMENT 'TEMP / HUM',
  event_time          DATETIME     NOT NULL COMMENT '报警时刻，对应 alarm.event_time',
  dispose_status      VARCHAR(16)  NOT NULL COMMENT 'ACKED / PROCESSING / CLOSED',
  dispose_person_id   BIGINT       DEFAULT NULL COMMENT '处置人id',
  dispose_person_name VARCHAR(32)  DEFAULT NULL COMMENT '处置人名字（快照，不随用户改名而变）',
  note                VARCHAR(255) DEFAULT NULL COMMENT '处置备注',
  created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                      ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_alarm (device_id, alarm_type, event_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报警处置表';
