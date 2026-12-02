package com.example.iot.vo;

import lombok.Data;

/**
 * 用户视图对象。只暴露 id / username / role，绝不返回密码。
 */
@Data
public class UserVO {
    private Long id;
    private String username;
    private String role;
}
