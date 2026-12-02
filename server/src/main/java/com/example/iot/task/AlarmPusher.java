package com.example.iot.task;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.iot.entities.Alarm;
import com.example.iot.mapper.AlarmMapper;
import com.example.iot.service.AlarmService;
import com.example.iot.service.SseService;
import jakarta.annotation.PostConstruct;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 定时推送器。每 3 秒查一次 id 大于游标的新报警，通过 SSE 广播给所有在线的大屏，并推进游标。
 */
@Component
public class AlarmPusher {
    private final AlarmMapper alarmMapper;
    private final SseService sseService;
    private Long lastId = 0L;
    public AlarmPusher(AlarmMapper alarmMapper, SseService sseService) {
        this.alarmMapper = alarmMapper;
        this.sseService = sseService;
    }
    @PostConstruct
    public void initLastId() {
        List<Alarm> list = alarmMapper.selectList(
                new QueryWrapper<Alarm>().orderByDesc("id").last("LIMIT 1"));
        if (!list.isEmpty()) {
            lastId = list.get(0).getId();
        }
        System.out.println("[SSE] 推送起点 id = " + lastId);
    }
    @Scheduled(fixedRate = 3000)
    public void pushNewAlarms() {
        List<Alarm> newAlarms = alarmMapper.selectList(
                new QueryWrapper<Alarm>()
                        .gt("id", lastId)
                        .orderByAsc("id"));

        if (newAlarms.isEmpty()) {
            return;
        }
        lastId = newAlarms.get(newAlarms.size() - 1).getId();
        sseService.broadcast("alarm", newAlarms);

        System.out.println("[SSE] 推送 " + newAlarms.size() + " 条报警，lastId=" + lastId);
    }
}
