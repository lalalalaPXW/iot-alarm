package com.example.iot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.iot.entities.Device;
import org.apache.ibatis.annotations.Mapper;

/**
 * 设备表的 Mapper。
 */
@Mapper
public interface DeviceMapper extends BaseMapper<Device> {
}
