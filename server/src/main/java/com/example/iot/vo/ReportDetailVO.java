package com.example.iot.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 报告详情。summary 是概览数字，sections 是各章节结构化数据，narrative 是中文正文。
 */
@Data
public class ReportDetailVO {
    private Long id;
    private LocalDate reportDate;
    private String type;
    private String title;
    private String generator;
    private Map<String, Object> summary;
    private List<Map<String, Object>> sections;
    private String narrative;
    private String createdByName;
    private LocalDateTime createdAt;
}