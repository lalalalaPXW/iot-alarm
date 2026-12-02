package com.example.iot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.iot.entities.AuditLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 审计表的 Mapper。
 */
@Mapper
public interface AuditLogMapper extends BaseMapper<AuditLog> {

}
