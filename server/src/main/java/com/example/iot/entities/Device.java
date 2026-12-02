package com.example.iot.entities;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 设备表 device 的实体。device_status 是状态机的当前状态。
 */
@Data
@TableName("device")
public class Device {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String deviceId;
    private String deviceName;
    private String deviceLocation;
    private String deviceStatus;
    private String statusReason;
    private LocalDateTime statusChangedAt;
    private LocalDate installedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
