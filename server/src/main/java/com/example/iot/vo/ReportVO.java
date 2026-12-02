package com.example.iot.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 报告列表项（不含正文，列表不需要那么重）。
 */
@Data
public class ReportVO {
    private Long id;
    private LocalDate reportDate;
    private String type;
    private String title;
    private String generator;
    private String createdByName;
    private LocalDateTime createdAt;
}