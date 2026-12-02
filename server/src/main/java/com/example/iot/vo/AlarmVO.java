package com.example.iot.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报警视图对象。比实体多了处置状态（来自 dispose 表）。
 */
@Data
public class AlarmVO {
    private Long id;
    private String deviceId;
    private String alarmType;
    private BigDecimal metricValue;
    private BigDecimal threshold;
    private LocalDateTime eventTime;
    private String alarmLevel;
    private String ackStatus;
    private String ackBy;
    private String ackNote;
    private LocalDateTime ackAt;
}
