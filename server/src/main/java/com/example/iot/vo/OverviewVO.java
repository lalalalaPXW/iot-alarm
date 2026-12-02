package com.example.iot.vo;

import lombok.Data;

/**
 * 大屏概览的字段集合。
 */
@Data
public class OverviewVO {
    private String date;
    private long alarmCount;
    private long tempCount;
    private long humCount;
    private long criticalCount;
    private long messageCount;
    private long alarmMessageCount;
    private double alarmRate;
    private long alarmingSensors;
    private long repairingSensors;
    private long activeSensors;
}
