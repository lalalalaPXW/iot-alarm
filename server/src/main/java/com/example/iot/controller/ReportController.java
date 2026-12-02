package com.example.iot.controller;

import com.example.iot.common.ApiResponse;
import com.example.iot.common.BusinessException;
import com.example.iot.common.PageResult;
import com.example.iot.service.ReportService;
import com.example.iot.vo.ReportDetailVO;
import com.example.iot.vo.ReportVO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * 报告接口。列表、详情、生成（模板生成，管理员）。
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping
    public ApiResponse<PageResult<ReportVO>> list(@RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(reportService.page(page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<ReportDetailVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(reportService.detail(id));
    }

    @PostMapping("/generate")
    public ApiResponse<ReportDetailVO> generate(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "DAILY") String type,
            @RequestAttribute("role") String role,
            @RequestAttribute("userId") Long userId,
            @RequestAttribute("username") String username) {

        if (!"ADMIN".equals(role)) {
            throw new BusinessException(403, "只有管理员可以生成报告");
        }
        LocalDate d = (date == null) ? LocalDate.now() : date;
        return ApiResponse.ok(reportService.generate(d, type, userId, username));
    }
}