package com.example.iot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.iot.entities.Alarm;
import com.example.iot.vo.MinuteStatVO;
import com.example.iot.vo.SensorStatVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 报警表的 Mapper。除 BaseMapper 的增删改查外，还手写了几个统计 SQL（每分钟、按设备、报警设备数）。
 */
@Mapper
public interface AlarmMapper extends BaseMapper<Alarm> {
    @Select("SELECT COUNT(DISTINCT device_id) FROM alarm WHERE event_time >=#{eventTime}")
    long countAlarmingDevice(@Param("eventTime") LocalDateTime eventTime);
    @Select("SELECT COUNT(DISTINCT device_id,event_time) FROM alarm WHERE event_time >=#{start} AND event_time <#{end}")
    long countAlarmMessages(@Param("start") LocalDateTime dayStart, @Param("end") LocalDateTime dayEnd);
    @Select("SELECT DATE_FORMAT(event_time, '%H:%i') AS minute,SUM(alarm_type = 'TEMP') AS tempCnt,SUM(alarm_type = 'HUM')  AS humCnt,COUNT(*) AS totalCnt FROM alarm WHERE event_time >= #{start} AND event_time < #{end} GROUP BY DATE_FORMAT(event_time, '%H:%i') ORDER BY minute")
    List<MinuteStatVO> selectMinuteStats(@Param("start")LocalDateTime dayStart,@Param("end")LocalDateTime dayEnd);
    @Select("SELECT a.device_id AS deviceId,d.device_name AS name,SUM(a.alarm_type = 'TEMP') AS tempCnt,SUM(a.alarm_type = 'HUM') AS humCnt,COUNT(*) AS totalCnt FROM alarm a LEFT JOIN device d ON d.device_id = a.device_id WHERE a.event_time >= #{start} AND a.event_time < #{end} GROUP BY a.device_id, d.device_name ORDER BY totalCnt DESC")
    List<SensorStatVO> selectSensorStats(@Param("start")LocalDateTime dayStart,@Param("end")LocalDateTime dayEnd);

}
