package com.example.iot.vo;

import lombok.Data;

/**
 * 每分钟统计：该分钟的温度条数、湿度条数、总条数。
 */
@Data
public class MinuteStatVO {
    private String minute;
    private long tempCnt;
    private long humCnt;
    private long totalCnt;
}
