package com.example.iot.entities;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报警表 alarm 的实体。唯一键 (device_id, alarm_type, event_time) 用来做幂等写入。
 */
@Data
@TableName("alarm")
public class Alarm {
    @TableId(type= IdType.AUTO)
    private Long id;
    private String deviceId;
    private String alarmType;
    private BigDecimal metricValue;
    private BigDecimal threshold;
    private LocalDateTime eventTime;
    private String alarmLevel;
}
