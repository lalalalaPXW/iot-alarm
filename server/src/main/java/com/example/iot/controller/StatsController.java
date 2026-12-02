package com.example.iot.controller;

import com.example.iot.common.ApiResponse;
import com.example.iot.service.StatsService;
import com.example.iot.vo.MinuteStatVO;
import com.example.iot.vo.SensorStatVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 统计接口。近 60 分钟报警趋势、按设备聚合排行。
 */
@RestController
@RequestMapping("/api/stats")
public class StatsController {
    private final StatsService statsService;
    public StatsController(StatsService statsService) {
        this.statsService = statsService;
    }
    @GetMapping("/minute")
    public ApiResponse<List<MinuteStatVO>> minuteStats(){
        return ApiResponse.ok(statsService.listLastHour());
    }
    @GetMapping("/sensor")
    public ApiResponse<List<SensorStatVO>> sensorStats(){
        return ApiResponse.ok(statsService.listSensorStats());
    }
}
