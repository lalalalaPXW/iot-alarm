package com.example.iot.common;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
/**
 * 接口限流。滑动窗口，按 key（这里是 userId）限制每分钟调用次数，用于保护 AI 问答这类昂贵接口。
 */
@Component
public class RateLimiter {
    private static final int LIMIT = 10;
    private static final long WINDOW_MS = 60_000L;

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public void check(String key) {
        long now = System.currentTimeMillis();
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > WINDOW_MS) {
                q.pollFirst();
            }
            if (q.size() >= LIMIT) {
                throw new BusinessException(42901, "请求过于频繁，请稍后再试（每分钟 10 次）");
            }
            q.addLast(now);
        }
    }
}