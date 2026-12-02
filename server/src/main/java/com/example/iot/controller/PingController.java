package com.example.iot.controller;
import com.example.iot.entities.DevelopmentProbe;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 健康探针。前端启动时用它判断后端是否在线。
 */
@RestController
public class PingController {
    @GetMapping("/api/ping")
    public DevelopmentProbe ping(){
        DevelopmentProbe developmentprobe = new DevelopmentProbe();
        developmentprobe.setOk(true);
        developmentprobe.setServerTime(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        return developmentprobe;
    }
}
