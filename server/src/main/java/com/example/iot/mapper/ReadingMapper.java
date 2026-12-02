package com.example.iot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.iot.entities.Reading;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 读数表的 Mapper。核心是 selectLatestPerDevice：每台设备取最新一条读数。
 */
@Mapper
public interface ReadingMapper extends BaseMapper<Reading> {
    @Select("SELECT t.device_id,t.event_time,t.t_value,t.h_value FROM tah t INNER JOIN (SELECT device_id,MAX(event_time) AS last_time FROM tah GROUP BY device_id)m ON m.device_id=t.device_id AND m.last_time=t.event_time")
    List<Reading> selectLatestPerDevice();
}
