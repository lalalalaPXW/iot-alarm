package com.example.iot.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.iot.common.PageResult;
import com.example.iot.entities.Alarm;
import com.example.iot.entities.AuditLog;
import com.example.iot.mapper.AuditLogMapper;
import org.springframework.stereotype.Service;

/**
 * 审计业务。只读查询 + 写审计（变更设备状态、处置报警时调用）。
 */
@Service
public class AuditService {
    private final AuditLogMapper auditLogMapper;
    public AuditService(AuditLogMapper auditLogMapper) {
        this.auditLogMapper = auditLogMapper;
    }
    public PageResult<AuditLog> page(int pageNo, int size){
        Page<AuditLog> page = new Page<>(pageNo, size);
        QueryWrapper<AuditLog> wrapper = new QueryWrapper<AuditLog>().orderByDesc("created_at");
        auditLogMapper.selectPage(page, wrapper);
        return PageResult.of(page);
    }
}
