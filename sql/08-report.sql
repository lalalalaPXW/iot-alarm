-- ============================================================
-- 分析报告表
-- 一行 = 一份报告（某天的日报，或某次手动生成）
-- 报告内容是"快照"：生成时是什么，以后就不变
-- ============================================================
CREATE TABLE IF NOT EXISTS report (
  id               BIGINT       PRIMARY KEY NOT NULL AUTO_INCREMENT COMMENT '主键Id',
  report_date      DATE         NOT NULL COMMENT '报告日期',
  report_type      VARCHAR(16)  NOT NULL COMMENT 'DAILY / MANUAL',
  title            VARCHAR(128) NOT NULL COMMENT '标题',
  summary_json     JSON                  COMMENT '概览数字',
  sections_json    JSON                  COMMENT '各章节结构化数据',
  narrative        MEDIUMTEXT            COMMENT '中文叙述正文',
  generator        VARCHAR(16)  NOT NULL COMMENT 'AI / TEMPLATE',
  created_by       BIGINT       DEFAULT NULL COMMENT '生成人id',
  created_by_name  VARCHAR(32)  DEFAULT NULL COMMENT '生成人名字（快照）',
  created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',
  UNIQUE KEY uk_date_type (report_date, report_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分析报告表';
