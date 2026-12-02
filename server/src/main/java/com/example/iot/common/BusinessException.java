package com.example.iot.common;

/**
 * 业务异常。业务代码里直接 throw，由全局异常处理器转成 { code, message }。
 */
public class BusinessException extends RuntimeException {
    private final int code;

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }

}
