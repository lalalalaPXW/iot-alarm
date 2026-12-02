package com.example.iot.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.iot.common.BusinessException;
import com.example.iot.common.PageResult;
import com.example.iot.entities.Alarm;
import com.example.iot.entities.Report;
import com.example.iot.mapper.AlarmMapper;
import com.example.iot.mapper.ReportMapper;
import com.example.iot.vo.DeviceVO;
import com.example.iot.vo.MinuteStatVO;
import com.example.iot.vo.OverviewVO;
import com.example.iot.vo.ReportDetailVO;
import com.example.iot.vo.ReportVO;
import com.example.iot.vo.SensorStatVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 报告生成。取当天数据 → 组织四个章节 → 写一段中文叙述 → 存库。同一天同一类型只存一份。
 */
@Service
public class ReportService {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final ReportMapper reportMapper;
    private final OverviewService overviewService;
    private final StatsService statsService;
    private final DeviceService deviceService;
    private final AlarmMapper alarmMapper;
    private final ObjectMapper objectMapper;

    public ReportService(ReportMapper reportMapper, OverviewService overviewService,
                         StatsService statsService, DeviceService deviceService,
                         AlarmMapper alarmMapper, ObjectMapper objectMapper) {
        this.reportMapper = reportMapper;
        this.overviewService = overviewService;
        this.statsService = statsService;
        this.deviceService = deviceService;
        this.alarmMapper = alarmMapper;
        this.objectMapper = objectMapper;
    }

    public PageResult<ReportVO> page(int pageNo, int size) {
        Page<Report> page = reportMapper.selectPage(new Page<>(pageNo, size),
                new QueryWrapper<Report>().orderByDesc("report_date").orderByDesc("id"));
        PageResult<ReportVO> result = new PageResult<>();
        result.setTotal(page.getTotal());
        result.setPage(page.getCurrent());
        result.setSize(page.getSize());
        result.setList(page.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    public ReportDetailVO detail(Long id) {
        Report r = reportMapper.selectById(id);
        if (r == null) {
            throw new BusinessException(404, "报告不存在");
        }
        return toDetail(r);
    }
    @Transactional
    public ReportDetailVO generate(LocalDate date, String type, Long userId, String userName) {
        String reportType = (type == null || type.isBlank()) ? "DAILY" : type.toUpperCase();

        Report exist = reportMapper.selectOne(new QueryWrapper<Report>()
                .eq("report_date", date).eq("report_type", reportType));
        if (exist != null) {
            return toDetail(exist);
        }

        OverviewVO ov = overviewService.getOverview(date.format(DAY));
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("alarmCount", ov.getAlarmCount());
        summary.put("criticalCount", ov.getCriticalCount());
        summary.put("alarmingSensors", ov.getAlarmingSensors());
        summary.put("repairingSensors", ov.getRepairingSensors());
        summary.put("activeSensors", ov.getActiveSensors());
        summary.put("messageCount", ov.getMessageCount());
        summary.put("alarmRate", ov.getAlarmRate());
        List<SensorStatVO> sensorStats = statsService.listSensorStats();
        List<Map<String, Object>> top = new ArrayList<>();
        for (SensorStatVO s : sensorStats) {
            if (top.size() >= 5) break;
            if (s.getTotalCnt() <= 0) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("deviceId", s.getDeviceId());
            m.put("name", s.getName());
            m.put("totalCnt", s.getTotalCnt());
            top.add(m);
        }
        LocalDateTime from = date.atStartOfDay();
        LocalDateTime to = date.plusDays(1).atStartOfDay();
        List<Alarm> criticalList = alarmMapper.selectList(new QueryWrapper<Alarm>()
                .eq("alarm_level", "CRITICAL")
                .ge("event_time", from).lt("event_time", to)
                .orderByDesc("event_time").last("LIMIT 5"));
        List<Map<String, Object>> critical = new ArrayList<>();
        for (Alarm a : criticalList) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("deviceId", a.getDeviceId());
            m.put("alarmType", a.getAlarmType());
            m.put("metricValue", a.getMetricValue());
            m.put("eventTime", a.getEventTime());
            critical.add(m);
        }
        List<Map<String, Object>> repair = new ArrayList<>();
        for (DeviceVO d : deviceService.listWithLatest()) {
            if (!"PENDING_REPAIR".equals(d.getStatus()) && !"REPAIRING".equals(d.getStatus())) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("deviceId", d.getDeviceId());
            m.put("location", d.getLocation());
            m.put("status", d.getStatus());
            m.put("reason", d.getStatusReason());
            repair.add(m);
        }
        List<Map<String, Object>> trend = new ArrayList<>();
        for (MinuteStatVO m0 : statsService.listLastHour()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("minute", m0.getMinute());
            m.put("totalCnt", m0.getTotalCnt());
            trend.add(m);
        }

        List<Map<String, Object>> sections = new ArrayList<>();
        sections.add(section("top", "报警最多的设备", top));
        sections.add(section("critical", "严重报警", critical));
        sections.add(section("repair", "维修与处置", repair));
        sections.add(section("trend", "近 60 分钟趋势", trend));

        String narrative = buildNarrative(date, ov, top, critical, repair);

        Report report = new Report();
        report.setReportDate(date);
        report.setReportType(reportType);
        report.setTitle(date.format(DAY) + " 告警" + ("DAILY".equals(reportType) ? "日报" : "报告"));
        report.setSummaryJson(write(summary));
        report.setSectionsJson(write(sections));
        report.setNarrative(narrative);
        report.setGenerator("TEMPLATE");
        report.setCreatedBy(userId);
        report.setCreatedByName(userName);
        report.setCreatedAt(LocalDateTime.now());
        reportMapper.insert(report);

        return toDetail(report);
    }

    private Map<String, Object> section(String key, String title, Object data) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("title", title);
        m.put("data", data);
        return m;
    }

    private String buildNarrative(LocalDate date, OverviewVO ov, List<Map<String, Object>> top,
                                  List<Map<String, Object>> critical, List<Map<String, Object>> repair) {
        StringBuilder sb = new StringBuilder();
        sb.append(date.format(DAY)).append(" 共产生报警 ").append(ov.getAlarmCount())
                .append(" 次，其中严重报警 ").append(ov.getCriticalCount()).append(" 次，")
                .append("当日报文 ").append(ov.getMessageCount()).append(" 条，报警率 ")
                .append(String.format("%.2f", ov.getAlarmRate())).append("%。");
        if (!top.isEmpty()) {
            Map<String, Object> first = top.get(0);
            sb.append("报警最集中的设备是 ").append(first.get("deviceId"))
                    .append("（").append(first.get("totalCnt")).append(" 次）。");
        }
        if (!critical.isEmpty()) {
            sb.append("当天出现 ").append(critical.size()).append(" 条严重报警，建议优先复查。");
        } else {
            sb.append("当天未出现严重报警。");
        }
        if (!repair.isEmpty()) {
            sb.append("当前有 ").append(repair.size()).append(" 台设备处于维修流程中。");
        } else {
            sb.append("当前没有设备处于维修流程。");
        }
        return sb.toString();
    }

    private String write(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return "{}";
        }
    }

    @SuppressWarnings("unchecked")
    private ReportDetailVO toDetail(Report r) {
        ReportDetailVO vo = new ReportDetailVO();
        vo.setId(r.getId());
        vo.setReportDate(r.getReportDate());
        vo.setType(r.getReportType());
        vo.setTitle(r.getTitle());
        vo.setGenerator(r.getGenerator());
        vo.setNarrative(r.getNarrative());
        vo.setCreatedByName(r.getCreatedByName());
        vo.setCreatedAt(r.getCreatedAt());
        try {
            if (r.getSummaryJson() != null) {
                vo.setSummary(objectMapper.readValue(r.getSummaryJson(), Map.class));
            }
            if (r.getSectionsJson() != null) {
                vo.setSections(objectMapper.readValue(r.getSectionsJson(), List.class));
            }
        } catch (Exception ignored) {
        }
        return vo;
    }

    private ReportVO toVO(Report r) {
        ReportVO vo = new ReportVO();
        vo.setId(r.getId());
        vo.setReportDate(r.getReportDate());
        vo.setType(r.getReportType());
        vo.setTitle(r.getTitle());
        vo.setGenerator(r.getGenerator());
        vo.setCreatedByName(r.getCreatedByName());
        vo.setCreatedAt(r.getCreatedAt());
        return vo;
    }
}