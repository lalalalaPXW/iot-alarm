package com.example.iot.entities;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 报告表 report 的实体。报告内容是快照，生成后不再变化。
 */
@Data
@TableName("report")
public class Report {
    @TableId(type = IdType.AUTO)
    private Long id;
    private LocalDate reportDate;
    private String reportType;
    private String title;
    private String summaryJson;
    private String sectionsJson;
    private String narrative;
    private String generator;
    private Long createdBy;
    private String createdByName;
    private LocalDateTime createdAt;
}