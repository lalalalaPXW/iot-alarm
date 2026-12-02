package com.example.iot.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * SSE 连接管理。维护所有 SseEmitter，负责广播、心跳（20 秒一次）和断线清理。
 */
@Service
public class SseService {
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(30 * 60 * 1000L);
        emitters.add(emitter);

        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));

        return emitter;
    }
    public void sendTo(SseEmitter emitter, String eventName, Object data) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(data));
        } catch (Exception e) {
            emitters.remove(emitter);
        }
    }

    public void broadcast(String eventName, Object data) {
        for (SseEmitter emitter : emitters) {
            sendTo(emitter, eventName, data);
        }
    }
    @Scheduled(fixedRate = 20000)
    public void heartbeat() {
        if (emitters.isEmpty()) {
            return;
        }
        broadcast("heartbeat", Map.of("t", System.currentTimeMillis()));
    }

    public int connectionCount() {
        return emitters.size();
    }
}