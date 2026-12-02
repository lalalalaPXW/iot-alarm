package com.example.iot.controller;

import com.example.iot.common.ApiResponse;
import com.example.iot.common.BusinessException;
import com.example.iot.common.PageResult;
import com.example.iot.entities.AuditLog;
import com.example.iot.service.AuditService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 审计接口。只有管理员能查，记录谁在什么时候改了什么。
 */
@RestController
@RequestMapping("/api")
public class AuditController {
    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    /** 审计日志只有管理员能看 */
    @GetMapping("/audit")
    public ApiResponse<PageResult<AuditLog>> list(@RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int size,
                                                  @RequestAttribute("role") String role) {
        if (!"ADMIN".equals(role)) {
            throw new BusinessException(403, "只有管理员可以查看审计日志");
        }
        return ApiResponse.ok(auditService.page(page, size));
    }
}
