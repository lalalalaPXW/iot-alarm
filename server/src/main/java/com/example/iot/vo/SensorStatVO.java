package com.example.iot.vo;

import lombok.Data;

/**
 * 按设备聚合的统计：该设备今日温度报警数、湿度报警数、总数。
 */
@Data
public class SensorStatVO {
    private String deviceId;
    private String name;
    private long tempCnt;
    private long humCnt;
    private long totalCnt;
}
