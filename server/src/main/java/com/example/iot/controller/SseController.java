package com.example.iot.controller;

import com.example.iot.service.AlarmService;
import com.example.iot.service.LatestAlarmCache;
import com.example.iot.service.OverviewService;
import com.example.iot.service.SseService;
import com.example.iot.vo.AlarmVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SSE 接口。连上先推一份快照（概览 + 最新报警），之后靠 AlarmPusher 推送新数据。
 */
@RestController
@RequestMapping("/api/sse")
public class SseController {
    private final SseService sseService;
    private final OverviewService overviewService;
    private final AlarmService alarmService;
    private final LatestAlarmCache latestAlarmCache;

    public SseController(SseService sseService, OverviewService overviewService,
                         AlarmService alarmService, LatestAlarmCache latestAlarmCache) {
        this.sseService = sseService;
        this.overviewService = overviewService;
        this.alarmService = alarmService;
        this.latestAlarmCache = latestAlarmCache;
    }

    @GetMapping("/stream")
    public SseEmitter stream() {
        SseEmitter emitter = sseService.subscribe();

        // 连上立刻推一份快照：前端刷新后不用再等下一轮轮询
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("overview", overviewService.getOverview(null));
        List<AlarmVO> latest = latestAlarmCache.latest(5);
        snapshot.put("latest", latest != null ? latest : alarmService.page(1, 5).getList());
        sseService.sendTo(emitter, "snapshot", snapshot);

        return emitter;
    }
}