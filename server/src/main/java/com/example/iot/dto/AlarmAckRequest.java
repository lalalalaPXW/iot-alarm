package com.example.iot.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报警处置请求体。用 (deviceId, alarmType, eventTime) 三键定位一条报警——同一时刻可能同时有温度、湿度两条。
 */
@Data
public class AlarmAckRequest {
    private String deviceId;
    private String alarmType;
    private LocalDateTime eventTime;
    private String status;
    private String note;
}
