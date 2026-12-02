package com.example.iot.service;

import com.example.iot.vo.AlarmVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import redis.clients.jedis.JedisPool;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 最新报警缓存（实验十一：Spark 把「不同传感器最新报警」写进 Redis）
 *
 * 读取约定（由 StreamingApp 写入）：
 *   iot:alarm:feed  LIST  全局最新 N 条，新数据在左端（LPUSH）
 *   iot:alarm:last  HASH  device_id -> 该设备最新一条
 *
 * Redis 不可用时返回 null，调用方退回 MySQL，保证页面不白屏。
 */
/**
 * 最新报警缓存（读 Redis）。
 * Redis 里没有数据或连不上时返回 null，调用方退回 MySQL，保证页面不会白屏。
 */
@Service
public class LatestAlarmCache {
    private static final String KEY_FEED = "iot:alarm:feed";
    private static final String KEY_LAST = "iot:alarm:last";
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ObjectMapper objectMapper;

    @Value("${app.redis.enabled:true}")
    private boolean enabled;

    @Value("${app.redis.host:localhost}")
    private String host;

    @Value("${app.redis.port:6379}")
    private int port;

    private volatile JedisPool pool;

    public LatestAlarmCache(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    private JedisPool pool() {
        if (pool == null) {
            synchronized (this) {
                if (pool == null) {
                    pool = new JedisPool(host, port);
                }
            }
        }
        return pool;
    }

    /**
     * 最新 N 条，新的在前
     * @return null 表示 Redis 没开或没数据，调用方应退回 MySQL
     */
    public List<AlarmVO> latest(int limit) {
        if (!enabled) {
            return null;
        }
        try (redis.clients.jedis.Jedis jedis = pool().getResource()) {
            List<String> raw = jedis.lrange(KEY_FEED, 0, limit - 1);
            if (raw == null || raw.isEmpty()) {
                return null;
            }
            List<AlarmVO> list = new ArrayList<>();
            for (String json : raw) {
                AlarmVO vo = toVO(json);
                if (vo != null) {
                    list.add(vo);
                }
            }
            return list.isEmpty() ? null : list;
        } catch (Exception e) {
            // Redis 没起、网络不通都走这里：不抛给前端
            System.out.println("[redis] 读取最新报警失败，退回 MySQL：" + e.getMessage());
            return null;
        }
    }

    /** 每台设备的最新一条（备用，Dashboard 想按设备展示时用） */
    public List<AlarmVO> latestPerDevice() {
        if (!enabled) {
            return null;
        }
        try (redis.clients.jedis.Jedis jedis = pool().getResource()) {
            Map<String, String> all = jedis.hgetAll(KEY_LAST);
            if (all == null || all.isEmpty()) {
                return null;
            }
            List<AlarmVO> list = new ArrayList<>();
            for (String json : all.values()) {
                AlarmVO vo = toVO(json);
                if (vo != null) {
                    list.add(vo);
                }
            }
            return list.isEmpty() ? null : list;
        } catch (Exception e) {
            System.out.println("[redis] 读取设备最新报警失败：" + e.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private AlarmVO toVO(String json) {
        try {
            Map<String, Object> m = objectMapper.readValue(json,
                    new TypeReference<LinkedHashMap<String, Object>>() {
                    });
            AlarmVO vo = new AlarmVO();
            vo.setDeviceId(String.valueOf(m.get("deviceId")));
            vo.setAlarmType(String.valueOf(m.get("alarmType")));
            vo.setMetricValue(new BigDecimal(String.valueOf(m.get("metricValue"))));
            vo.setThreshold(new BigDecimal(String.valueOf(m.get("threshold"))));
            vo.setAlarmLevel(String.valueOf(m.get("alarmLevel")));
            Object time = m.get("eventTime");
            vo.setEventTime(LocalDateTime.parse(String.valueOf(time), FMT));
            // Redis 里不带处置信息，默认未处置
            vo.setAckStatus("NONE");
            return vo;
        } catch (Exception e) {
            return null;
        }
    }
}