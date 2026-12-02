package com.example.iot.service;

import com.example.iot.mapper.AlarmMapper;
import com.example.iot.vo.MinuteStatVO;
import com.example.iot.vo.SensorStatVO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 统计业务。近 60 分钟趋势（按分钟补齐空桶）、按设备聚合排行。
 */
@Service
public class StatsService {
    private final AlarmMapper alarmMapper;
    public StatsService(AlarmMapper alarmMapper) {
        this.alarmMapper = alarmMapper;
    }
    public List<MinuteStatVO> listLastHour(){
        Map<String,MinuteStatVO> map = new HashMap<>();
        LocalDateTime now = LocalDateTime.now();          // 20:19:43.512
        LocalDateTime cur = now.withSecond(0).withNano(0); // 20:19:00
        LocalDateTime end = cur.plusMinutes(1);            // 20:20:00
        LocalDateTime start = end.minusMinutes(60);        // 19:20:00
        List<MinuteStatVO> listminute=alarmMapper.selectMinuteStats(start,end);
        for(MinuteStatVO m:listminute){
            map.put(m.getMinute(),m);
        }
        List<MinuteStatVO> result = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("HH:mm");

        for (int i = 0; i < 60; i++) {
            LocalDateTime t = start.plusMinutes(i);
            String key = t.format(fmt);

            MinuteStatVO vo = map.get(key);
            if (vo == null) {
                vo = new MinuteStatVO();
                vo.setMinute(key);
            }
            result.add(vo);
        }

        return result;
    }
    public List<SensorStatVO> listSensorStats(){
        LocalDate today = LocalDate.now();
        LocalDateTime start = today.atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();
        return alarmMapper.selectSensorStats(start,end);
    }
}
