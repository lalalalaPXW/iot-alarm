package com.example.iot.entities;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户表 sys_user 的实体。密码存 BCrypt 哈希，role 为 ADMIN / VIEWER。
 */
@Data
@TableName("sys_user")
public class SysUser {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String sysName;
    private String sysPassword;
    private String role;
    private boolean enabled;
    private LocalDateTime createdAt;
}
