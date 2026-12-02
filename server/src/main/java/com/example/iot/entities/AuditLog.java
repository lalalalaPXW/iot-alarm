package com.example.iot.entities;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审计表 audit 的实体。记录操作人、动作、对象、变更前后值、原因、IP。
 */
@Data
@TableName("audit")
public class AuditLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String sysName;
    private	String action;
    private String targetType;
    private String targetId;
    private String fromValue;
    private String toValue;
    private String reason;
    private String ip;
    private LocalDateTime createdAt;
}
