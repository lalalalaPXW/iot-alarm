package com.example.iot.entities;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 处置表 dispose 的实体。记录一条报警被谁处置、处置成什么状态、备注。
 */
@Data
@TableName("dispose")
public class Dispose {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String deviceId;
    private String alarmType;
    private LocalDateTime eventTime;
    private String disposeStatus;
    private Long disposePersonId;
    private String disposePersonName;
    private String note;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
