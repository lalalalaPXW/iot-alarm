-- ============================================================
--  IoT 传感器告警系统 · 数据库结构 v1.0
--  MySQL 8.0 / utf8mb4 / 时区统一 Asia/Shanghai
--  所有 DATETIME 均为本地时间（无时区列），全链路不做转换
--
--  写入方约定（详见 docs/data-contract.md）：
--    Spark  : sensor_reading / alarm_item / alarm_minute_stat
--    后端    : sensor / sys_user / sys_audit_log / alarm_ack / report
--  任何一方不得写对方的表。
-- ============================================================

CREATE DATABASE IF NOT EXISTS iot_alarm
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE iot_alarm;

-- ------------------------------------------------------------
-- 1. 传感器维度（后端维护）
-- ------------------------------------------------------------
CREATE TABLE sensor (
  id                BIGINT       NOT NULL AUTO_INCREMENT,
  code              VARCHAR(32)  NOT NULL COMMENT '设备编号，如 sensor_001',
  name              VARCHAR(64)  NOT NULL COMMENT '显示名称',
  location          VARCHAR(128) DEFAULT NULL COMMENT '安装位置',
  status            VARCHAR(20)  NOT NULL DEFAULT 'RUNNING'
                    COMMENT 'RUNNING/PENDING_REPAIR/REPAIRING/REPAIRED/DISABLED',
  status_reason     VARCHAR(255) DEFAULT NULL COMMENT '最近一次状态变更原因',
  status_changed_at DATETIME     DEFAULT NULL COMMENT '状态变更时间',
  installed_at      DATE         DEFAULT NULL,
  note              VARCHAR(255) DEFAULT NULL,
  created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                    ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='传感器维度表';

-- ------------------------------------------------------------
-- 2. 原始读数（Spark 写，只追加）
--    uk_device_event 是重放幂等的命根子
-- ------------------------------------------------------------
CREATE TABLE sensor_reading (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  device_id   VARCHAR(32)  NOT NULL,
  temperature DECIMAL(4,1) NOT NULL COMMENT '温度，1 位小数',
  humidity    DECIMAL(4,1) NOT NULL COMMENT '湿度，1 位小数',
  temp_alarm  TINYINT      NOT NULL DEFAULT 0 COMMENT '温度是否超阈值 0/1，仅用于对账',
  hum_alarm   TINYINT      NOT NULL DEFAULT 0 COMMENT '湿度是否超阈值 0/1，仅用于对账',
  event_time  DATETIME     NOT NULL COMMENT '数据产生时间（消息 timestamp）',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '入库时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_device_event (device_id, event_time),
  KEY idx_event (event_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='原始读数，一条报文一行';

-- ------------------------------------------------------------
-- 3. 报警条目（Spark 写，只追加）
--    一行 = 一条报警；一条报文可能产生 0/1/2 行
--    uk_alarm 保证重放不重复计数
-- ------------------------------------------------------------
CREATE TABLE alarm_item (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  device_id    VARCHAR(32)  NOT NULL,
  alarm_type   VARCHAR(8)   NOT NULL COMMENT 'TEMP / HUM',
  metric_value DECIMAL(4,1) NOT NULL COMMENT '触发时的实测值',
  threshold    DECIMAL(4,1) NOT NULL COMMENT '触发时使用的阈值（30.0 / 60.0）',
  level        VARCHAR(8)   NOT NULL COMMENT 'WARNING / CRITICAL',
  event_time   DATETIME     NOT NULL COMMENT '报警时刻 = 报文 event_time',
  minute_start DATETIME     NOT NULL COMMENT '所属自然分钟，如 10:32:00',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_alarm (device_id, alarm_type, event_time),
  KEY idx_event (event_time),
  KEY idx_minute (minute_start),
  KEY idx_device_event (device_id, event_time),
  KEY idx_type_level (alarm_type, level)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报警条目（一条报警一行）';

-- ------------------------------------------------------------
-- 4. 分钟聚合（Spark 写，覆盖语义，不是累加）
--    每分钟每个传感器一行，宽表两列计数
-- ------------------------------------------------------------
CREATE TABLE alarm_minute_stat (
  id           BIGINT      NOT NULL AUTO_INCREMENT,
  minute_start DATETIME    NOT NULL COMMENT '自然分钟起点，如 10:32:00',
  device_id    VARCHAR(32) NOT NULL,
  temp_cnt     INT         NOT NULL DEFAULT 0,
  hum_cnt      INT         NOT NULL DEFAULT 0,
  total_cnt    INT         NOT NULL DEFAULT 0,
  update_time  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP
               ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_minute_device (minute_start, device_id),
  KEY idx_minute (minute_start)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='每分钟报警次数（覆盖写）';

-- ------------------------------------------------------------
-- 5. 用户（后端维护）
-- ------------------------------------------------------------
CREATE TABLE sys_user (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  username   VARCHAR(32)  NOT NULL,
  password   VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希',
  role       VARCHAR(16)  NOT NULL COMMENT 'VIEWER / ADMIN',
  enabled    TINYINT      NOT NULL DEFAULT 1,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户';

-- ------------------------------------------------------------
-- 6. 审计 / 操作日志（后端写）
--    一表两用：安全审计 + 大屏"维修与处置动态"
-- ------------------------------------------------------------
CREATE TABLE sys_audit_log (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  user_id     BIGINT       DEFAULT NULL,
  username    VARCHAR(32)  DEFAULT NULL,
  action      VARCHAR(32)  NOT NULL
              COMMENT 'LOGIN/LOGOUT/SENSOR_STATUS_CHANGE/ALARM_ACK/REPORT_GENERATE',
  target_type VARCHAR(16)  DEFAULT NULL COMMENT 'SENSOR/ALARM/REPORT/USER',
  target_id   VARCHAR(64)  DEFAULT NULL,
  from_value  VARCHAR(64)  DEFAULT NULL COMMENT '状态变更前',
  to_value    VARCHAR(64)  DEFAULT NULL COMMENT '状态变更后',
  reason      VARCHAR(255) DEFAULT NULL,
  detail      JSON         DEFAULT NULL,
  ip          VARCHAR(64)  DEFAULT NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_created (created_at),
  KEY idx_action_created (action, created_at),
  KEY idx_target (target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审计与操作日志';

-- ------------------------------------------------------------
-- 7. 告警处置（后端写）
--    用自然键关联报警条目，避免依赖 Spark 生成的自增 id
-- ------------------------------------------------------------
CREATE TABLE alarm_ack (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  device_id  VARCHAR(32)  NOT NULL,
  alarm_type VARCHAR(8)   NOT NULL,
  event_time DATETIME     NOT NULL,
  status     VARCHAR(16)  NOT NULL COMMENT 'ACKED/PROCESSING/CLOSED',
  ack_by     BIGINT       DEFAULT NULL,
  ack_at     DATETIME     DEFAULT NULL,
  note       VARCHAR(255) DEFAULT NULL,
  updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
             ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_alarm (device_id, alarm_type, event_time),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报警处置记录';

-- ------------------------------------------------------------
-- 8. 报告（后端写）
-- ------------------------------------------------------------
CREATE TABLE report (
  id            BIGINT      NOT NULL AUTO_INCREMENT,
  report_date   DATE        NOT NULL,
  type          VARCHAR(16) NOT NULL COMMENT 'DAILY / MANUAL',
  title         VARCHAR(128) NOT NULL,
  summary_json  JSON        DEFAULT NULL COMMENT '概览数字',
  sections_json JSON        DEFAULT NULL COMMENT '各章节结构化数据',
  narrative_md  MEDIUMTEXT  COMMENT '中文叙述（AI 或模板生成）',
  generator     VARCHAR(16) NOT NULL COMMENT 'AI / TEMPLATE',
  created_by    BIGINT      DEFAULT NULL,
  created_at    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_date_type (report_date, type),
  KEY idx_date (report_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分析报告';
