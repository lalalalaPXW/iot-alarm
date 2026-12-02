package com.example.iot.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.iot.entities.Alarm;
import com.example.iot.entities.Device;
import com.example.iot.entities.Reading;
import com.example.iot.mapper.AlarmMapper;
import com.example.iot.mapper.DeviceMapper;
import com.example.iot.mapper.ReadingMapper;
import com.example.iot.vo.OverviewVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;

/**
 * 概览统计。今日报警数、严重数、报文数、报警率、在线设备数等口径都在这里。
 */
@Service
public class OverviewService {
    @Autowired
    AlarmMapper alarmMapper;
    @Autowired
    ReadingMapper readingMapper;
    @Autowired
    DeviceMapper deviceMapper;
    public OverviewVO getOverview(String date) {
        OverviewVO overviewVO = new OverviewVO();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");

        LocalDate day = (date == null || date.isEmpty())
                ? LocalDate.now()
                : LocalDate.parse(date, fmt);

        overviewVO.setDate(day.format(fmt));
        LocalDateTime dayStart = day.atStartOfDay();
        LocalDateTime dayEnd = dayStart.plusDays(1);
        QueryWrapper<Alarm> qw0 = new QueryWrapper<>();
        qw0.ge("event_time", dayStart);
        qw0.lt("event_time", dayEnd);
        long alarmCount = alarmMapper.selectCount(qw0);
        QueryWrapper<Alarm> qw1 = new QueryWrapper<>();
        qw1.ge("event_time", dayStart);
        qw1.lt("event_time", dayEnd);
        qw1.eq("alarm_type", "TEMP");
        long tempCount = alarmMapper.selectCount(qw1);
        QueryWrapper<Alarm> qw2 = new QueryWrapper<>();
        qw2.ge("event_time", dayStart);
        qw2.lt("event_time", dayEnd);
        qw2.eq("alarm_type", "HUM");
        long humCount = alarmMapper.selectCount(qw2);
        QueryWrapper<Alarm> qw3 = new QueryWrapper<>();
        qw3.ge("event_time", dayStart);
        qw3.lt("event_time", dayEnd);
        qw3.eq("alarm_level", "CRITICAL");
        long critcialCount = alarmMapper.selectCount(qw3);
        QueryWrapper<Reading> qw4 = new QueryWrapper<>();
        qw4.ge("event_time", dayStart);
        qw4.lt("event_time", dayEnd);
        long messageCount = readingMapper.selectCount(qw4);
        QueryWrapper<Device> qw5 = new QueryWrapper<>();
        qw5.in("device_status","PENDING_REPAIR","REPAIRING");
        long repairingSensors = deviceMapper.selectCount(qw5);
        QueryWrapper<Device> qw6 = new QueryWrapper<>();
        qw6.in("device_status","RUNNING","REPAIRED");
        long activeSensors = deviceMapper.selectCount(qw6);
        long alarmMessageCount = alarmMapper.countAlarmMessages(dayStart,dayEnd);
        long alarmingSensors = alarmMapper.countAlarmingDevice(LocalDateTime.now().minusSeconds(60));
        double alarmRate = messageCount == 0
                ? 0.0
                : alarmMessageCount * 100.0 / messageCount;
        overviewVO.setAlarmCount(alarmCount);
        overviewVO.setTempCount(tempCount);
        overviewVO.setHumCount(humCount);
        overviewVO.setCriticalCount(critcialCount);
        overviewVO.setActiveSensors(activeSensors);
        overviewVO.setAlarmingSensors(alarmingSensors);
        overviewVO.setMessageCount(messageCount);
        overviewVO.setAlarmMessageCount(alarmMessageCount);
        overviewVO.setAlarmRate(alarmRate);
        overviewVO.setRepairingSensors(repairingSensors);
        return overviewVO;
    }
}
