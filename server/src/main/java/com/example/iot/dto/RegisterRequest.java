package com.example.iot.dto;

import lombok.Data;

/**
 * 注册请求体。role 留空默认 VIEWER。
 */
@Data
public class RegisterRequest {
    private String username;
    private String password;
    /** VIEWER / ADMIN，留空默认 VIEWER */
    private String role;
}