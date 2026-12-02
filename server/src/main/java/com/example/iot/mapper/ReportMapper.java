package com.example.iot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.iot.entities.Report;
import org.apache.ibatis.annotations.Mapper;

/**
 * 报告表的 Mapper。
 */
@Mapper
public interface ReportMapper extends BaseMapper<Report> {
}