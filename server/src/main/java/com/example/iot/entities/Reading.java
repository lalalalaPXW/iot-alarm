package com.example.iot.entities;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 读数表 tah 的实体（温度 + 湿度 + 产生时间）。
 */
@Data
@TableName("tah")
public class Reading {
    @TableId(type= IdType.AUTO)
    private Long id;
    private String deviceId;
    private BigDecimal tValue;
    private BigDecimal hValue;
    private LocalDateTime eventTime;
}
