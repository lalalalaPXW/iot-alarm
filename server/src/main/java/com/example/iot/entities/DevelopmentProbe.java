package com.example.iot.entities;

import lombok.Data;

/**
 * 开发用探针实体（调试用途）。
 */
@Data
public class DevelopmentProbe {
    private boolean ok;
    private String serverTime;
}
