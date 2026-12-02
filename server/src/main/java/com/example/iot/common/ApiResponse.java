package com.example.iot.common;

import lombok.Data;

/**
 * 统一响应体。
 * 所有接口都返回 { code, message, data, traceId }：
 *   code == 0 表示成功（注意不是 HTTP 状态码）
 *   业务失败时 HTTP 仍是 200，靠 code 区分
 * 前端 axios 拦截器就是按这个约定解包的。
 */
@Data
public class ApiResponse<T> {

    private int code;
    private String message;
    private T data;
    private String traceId;

    public static <T> ApiResponse<T> ok(T data) {
        ApiResponse<T> r = new ApiResponse<>();
        r.code = 0;
        r.message = "ok";
        r.data = data;
        return r;
    }

    public static <T> ApiResponse<T> fail(int code, String message) {
        ApiResponse<T> r = new ApiResponse<>();
        r.code = code;
        r.message = message;
        return r;
    }
}
