package com.example.iot.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.iot.common.BusinessException;
import com.example.iot.common.PageResult;
import com.example.iot.entities.Alarm;
import com.example.iot.entities.AuditLog;
import com.example.iot.entities.Dispose;
import com.example.iot.mapper.AlarmMapper;
import com.example.iot.mapper.AuditLogMapper;
import com.example.iot.mapper.DisposeMapper;
import com.example.iot.vo.AlarmVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 报警业务。分页查询、处置（写 dispose + 审计），处置状态为 NONE/ACKED/PROCESSING/CLOSED。
 */
@Service
public class AlarmService {
    private final AlarmMapper alarmMapper;
    private final DisposeMapper disposeMapper;
    private final AuditLogMapper auditLogMapper;
    public AlarmService(AlarmMapper alarmMapper, DisposeMapper disposeMapper, AuditLogMapper auditLogMapper) {
        this.alarmMapper = alarmMapper;
        this.disposeMapper = disposeMapper;
        this.auditLogMapper = auditLogMapper;
    }
    public PageResult<AlarmVO> page(int pageNo, int size){
        Page<Alarm> page = new Page<>(pageNo, size);
        QueryWrapper<Alarm> wrapper = new QueryWrapper<Alarm>().orderByDesc("event_time");
        alarmMapper.selectPage(page, wrapper);
        List<Alarm> alarms = page.getRecords();
        Map<String, Dispose> disposeMap = new HashMap<>();
        if (!alarms.isEmpty()) {
            Set<String> deviceIds = new HashSet<>();
            for (Alarm a : alarms) {
                deviceIds.add(a.getDeviceId());
            }
            List<Dispose> disposes = disposeMapper.selectList(
                    new QueryWrapper<Dispose>().in("device_id", deviceIds));
            for (Dispose d : disposes) {
                String key = d.getDeviceId() + "|" + d.getAlarmType() + "|" + d.getEventTime();
                disposeMap.put(key, d);
            }
        }
        List<AlarmVO> voList = new ArrayList<>();

        for (Alarm a : alarms) {
            AlarmVO vo = new AlarmVO();
            vo.setId(a.getId());
            vo.setDeviceId(a.getDeviceId());
            vo.setAlarmType(a.getAlarmType());
            vo.setMetricValue(a.getMetricValue());
            vo.setThreshold(a.getThreshold());
            vo.setEventTime(a.getEventTime());
            vo.setAlarmLevel(a.getAlarmLevel());

            String key = a.getDeviceId() + "|" + a.getAlarmType() + "|" + a.getEventTime();
            Dispose d = disposeMap.get(key);

            if (d != null) {
                vo.setAckStatus(d.getDisposeStatus());
                vo.setAckBy(d.getDisposePersonName());
                vo.setAckNote(d.getNote());
                vo.setAckAt(d.getUpdatedAt());
            } else {
                vo.setAckStatus("NONE");
            }

            voList.add(vo);
        }

        PageResult<AlarmVO> result = new PageResult<>();
        result.setList(voList);
        result.setTotal(page.getTotal());
        result.setPage(page.getCurrent());
        result.setSize(page.getSize());
        return result;
    }
    @Transactional
    public void ack(String deviceId, String alarmType, LocalDateTime eventTime,
                    String status, String note,
                    Long operatorId, String operatorName, String ip) {
        if (!"ACKED".equals(status)
                && !"PROCESSING".equals(status)
                && !"CLOSED".equals(status)) {
            throw new BusinessException(400, "无效的处置状态");
        }
        QueryWrapper<Dispose> wrapper = new QueryWrapper<Dispose>()
                .eq("device_id", deviceId)
                .eq("alarm_type", alarmType)
                .eq("event_time", eventTime);
        Dispose existing = disposeMapper.selectOne(wrapper);
        String oldStatus = (existing == null) ? null : existing.getDisposeStatus();
        if (existing == null) {
            Dispose d = new Dispose();
            d.setDeviceId(deviceId);
            d.setAlarmType(alarmType);
            d.setEventTime(eventTime);
            d.setDisposeStatus(status);
            d.setDisposePersonId(operatorId);
            d.setDisposePersonName(operatorName);
            d.setNote(note);
            disposeMapper.insert(d);
        } else {
            existing.setDisposeStatus(status);
            existing.setDisposePersonId(operatorId);
            existing.setDisposePersonName(operatorName);
            existing.setNote(note);
            disposeMapper.updateById(existing);
        }
        AuditLog log = new AuditLog();
        log.setUserId(operatorId);
        log.setSysName(operatorName);
        log.setAction("ALARM_ACK");
        log.setTargetType("ALARM");
        log.setTargetId(deviceId);
        log.setFromValue(oldStatus);
        log.setToValue(status);
        log.setReason(note);
        log.setIp(ip);
        auditLogMapper.insert(log);
    }
}
