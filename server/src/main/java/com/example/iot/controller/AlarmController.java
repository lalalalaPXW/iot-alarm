package com.example.iot.controller;

import com.example.iot.common.ApiResponse;
import com.example.iot.common.PageResult;
import com.example.iot.dto.AlarmAckRequest;
import com.example.iot.service.AlarmService;
import com.example.iot.service.LatestAlarmCache;
import com.example.iot.vo.AlarmVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 报警接口。分页查询、最新 N 条（优先读 Redis）、报警处置。
 */
@RestController
@RequestMapping("/api")
public class AlarmController {
    private final AlarmService alarmService;
    private final LatestAlarmCache latestAlarmCache;

    public AlarmController(AlarmService alarmService, LatestAlarmCache latestAlarmCache) {
        this.alarmService = alarmService;
        this.latestAlarmCache = latestAlarmCache;
    }

    @GetMapping("/alarms")
    public ApiResponse<PageResult<AlarmVO>> list(@RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(alarmService.page(page, size));
    }

    /**
     * 最新报警：优先读 Redis（Spark 实时写入 iot:alarm:feed），没有就退回 MySQL
     */
    @GetMapping("/alarms/latest")
    public ApiResponse<List<AlarmVO>> latest(@RequestParam(defaultValue = "5") int limit) {
        int n = Math.max(1, Math.min(limit, 50));
        List<AlarmVO> cached = latestAlarmCache.latest(n);
        if (cached != null) {
            return ApiResponse.ok(cached);
        }
        return ApiResponse.ok(alarmService.page(1, n).getList());
    }

    /** 报警处置：值班员和管理员都可以 */
    @PostMapping("/alarms/ack")
    public ApiResponse<Void> ack(@RequestBody AlarmAckRequest req,
                                 @RequestAttribute("userId") Long userId,
                                 @RequestAttribute("username") String username,
                                 HttpServletRequest request) {
        alarmService.ack(req.getDeviceId(), req.getAlarmType(), req.getEventTime(),
                req.getStatus(), req.getNote(), userId, username, request.getRemoteAddr());
        return ApiResponse.ok(null);
    }
}
