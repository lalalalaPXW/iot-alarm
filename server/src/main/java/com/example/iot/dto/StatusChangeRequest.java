package com.example.iot.dto;

import lombok.Data;

/**
 * 设备状态变更请求体。status 是目标状态，reason 会写进审计。
 */
@Data
public class StatusChangeRequest {
    private String status;
    private String reason;
}
