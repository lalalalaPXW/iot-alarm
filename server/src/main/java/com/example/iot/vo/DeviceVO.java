package com.example.iot.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 设备视图对象。设备信息 + 最新一条读数 + 是否正在报警。
 */
@Data
public class DeviceVO {
    private String deviceId;
    private String name;
    private String location;
    private String status;
    private String statusReason;
    private LocalDateTime statusChangedAt;
    private BigDecimal temperature;
    private BigDecimal humidity;
    private LocalDateTime lastEventTime;
    private boolean alarming;
}
