package com.example.iot.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.iot.common.BusinessException;
import com.example.iot.entities.AuditLog;
import com.example.iot.entities.Device;
import com.example.iot.entities.Reading;
import com.example.iot.mapper.AuditLogMapper;
import com.example.iot.mapper.DeviceMapper;
import com.example.iot.mapper.ReadingMapper;
import com.example.iot.vo.DeviceVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 设备业务。清单 + 最新读数、状态机流转校验、变更后写审计并广播 SSE。
 */
@Service
public class DeviceService {
    private final ReadingMapper readingMapper;
    private final DeviceMapper deviceMapper;
    private final AuditLogMapper auditLogMapper;
    private final SseService sseService;

    public DeviceService(ReadingMapper readingMapper, DeviceMapper deviceMapper,
                         AuditLogMapper auditLogMapper, SseService sseService) {
        this.deviceMapper = deviceMapper;
        this.readingMapper = readingMapper;
        this.auditLogMapper = auditLogMapper;
        this.sseService = sseService;
    }

    public List<Device> listAll() {
        return deviceMapper.selectList(null);
    }

    public List<DeviceVO> listWithLatest(){
        List<Device> devices = deviceMapper.selectList(null);
        List<Reading> latestList = readingMapper.selectLatestPerDevice();
        Map<String,Reading> latestMap = new HashMap<>();
        for (Reading r:latestList){
            latestMap.put(r.getDeviceId(), r);
        }
        List<DeviceVO> result = new ArrayList<>();
        for(Device d:devices){
            result.add(toVO(d, latestMap.get(d.getDeviceId())));
        }
        return result;
    }

    /** 单台设备的 VO（复用 listWithLatest 的装配逻辑） */
    public DeviceVO getVO(String deviceId) {
        Device d = deviceMapper.selectOne(new QueryWrapper<Device>().eq("device_id", deviceId));
        if (d == null) {
            return null;
        }
        Map<String,Reading> latestMap = new HashMap<>();
        for (Reading r : readingMapper.selectLatestPerDevice()) {
            latestMap.put(r.getDeviceId(), r);
        }
        return toVO(d, latestMap.get(deviceId));
    }

    private DeviceVO toVO(Device d, Reading r) {
        DeviceVO vo = new DeviceVO();
        vo.setDeviceId(d.getDeviceId());
        vo.setName(d.getDeviceName());
        vo.setLocation(d.getDeviceLocation());
        vo.setStatus(d.getDeviceStatus());
        vo.setStatusReason(d.getStatusReason());
        vo.setStatusChangedAt(d.getStatusChangedAt());

        if (r != null) {
            vo.setTemperature(r.getTValue());
            vo.setHumidity(r.getHValue());
            vo.setLastEventTime(r.getEventTime());
        }

        boolean alarming = r != null
                && "RUNNING".equals(d.getDeviceStatus())
                && (r.getTValue().compareTo(new BigDecimal("30.0")) > 0
                || r.getHValue().compareTo(new BigDecimal("60.0")) > 0);
        vo.setAlarming(alarming);
        return vo;
    }

    private boolean canTransit(String from, String to) {
        if (from.equals(to)) {
            return false;
        }
        switch (from) {
            case "RUNNING":
                return to.equals("PENDING_REPAIR") || to.equals("DISABLED");
            case "PENDING_REPAIR":
                return to.equals("REPAIRING") || to.equals("RUNNING") || to.equals("DISABLED");
            case "REPAIRING":
                return to.equals("REPAIRED") || to.equals("DISABLED");
            case "REPAIRED":
                return to.equals("RUNNING") || to.equals("DISABLED");
            case "DISABLED":
                return to.equals("RUNNING");
            default:
                return false;
        }
    }

    @Transactional
    public void changeStatus(String deviceId, String newStatus, String reason, Long operatorId, String operatorName, String ip){
        Device device = deviceMapper.selectOne(new QueryWrapper<Device>().eq("device_id", deviceId));
        if (device == null) {
            throw new BusinessException(404, "设备不存在");
        }
        String from = device.getDeviceStatus();
        if (!canTransit(from, newStatus)) {
            throw new BusinessException(400, "不能从 " + from + " 变更为 " + newStatus);
        }
        LocalDateTime now = LocalDateTime.now();

        device.setDeviceStatus(newStatus);
        device.setStatusReason(reason);
        device.setStatusChangedAt(now);
        deviceMapper.updateById(device);

        AuditLog log = new AuditLog();
        log.setUserId(operatorId);
        log.setSysName(operatorName);
        log.setAction("SENSOR_STATUS_CHANGE");
        log.setTargetType("DEVICE");
        log.setTargetId(deviceId);
        log.setFromValue(from);
        log.setToValue(newStatus);
        log.setReason(reason);
        log.setIp(ip);
        log.setCreatedAt(now);
        auditLogMapper.insert(log);

        // 推给所有大屏连接：状态变了，前端就地改那一行
        DeviceVO vo = getVO(deviceId);
        if (vo != null) {
            sseService.broadcast("status", vo);
        }
    }
}