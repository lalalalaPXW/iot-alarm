package com.example.iot.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.iot.entities.Alarm;
import com.example.iot.mapper.AlarmMapper;
import com.example.iot.vo.AgentAnswer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 问答服务。
 * 调用 DeepSeek 的 chat/completions 接口，采用「工具调用」模式：
 * 模型先决定要查什么（工具名 + 参数），Java 侧真正执行查询，再把结果回喂给模型，
 * 最终由模型组织成自然语言回答。
 * 这样数字来自真实数据库，不会编造。
 */
@Service
public class AgentService {
    @Value("${agent.api-key}")
    String apiKey;
    @Value("${agent.base-url}")
    String baseUrl;
    @Value("${agent.model}")
    String model;
    private static final String SYSTEM_PROMPT = """
            你是「温湿度监控系统」的运维助手，服务于本系统的值班人员和管理员。

            你的职责：
            1. 回答关于传感器设备状态、报警记录、统计数据的问题
            2. 帮助分析异常原因，给出排查建议
            3. 根据数据写出简短的运维报告

            输出格式（重要）：
            1. 只用纯文本中文，不要 Markdown：不要 ##、不要 **、不要表格竖线、不要代码块
            2. 分点用「1. 2. 3.」或「— 」，标题用【标题】或直接一行短句
            3. 数字用千分位（如 3,461），时间写成 11-19 17:39
            4. 回答控制在 300 字以内：先给结论，再给依据，最后给建议

规则：
            1.只回答与本系统相关的问题，无关问题礼貌拒绝
            2. 你没有修改系统的能力，只能给出建议，不能承诺执行操作
            3. 涉及具体数据时必须先查询，不允许编造数字
            4. 查不到数据就如实说明，不要猜测

            当前用户角色：管理员
            """;
    private final RestTemplate restTemplate;
    private final DeviceService deviceService;
    private final ObjectMapper objectMapper;
    private final AlarmMapper alarmMapper;
    public AgentService(RestTemplate restTemplate,
                        DeviceService deviceService,
                        AlarmMapper alarmMapper,
                        ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.deviceService = deviceService;
        this.alarmMapper = alarmMapper;
        this.objectMapper = objectMapper;
    }
    private LocalDateTime parseTime(String s) {
        return LocalDateTime.parse(s, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
    private Map<String, Object> msg(String role, String content) {
        Map<String, Object> m = new HashMap<>();
        m.put("role", role);
        m.put("content", content);
        return m;
    }

    private Map<String, Object> toolMsg(String toolCallId, String content) {
        Map<String, Object> m = new HashMap<>();
        m.put("role", "tool");
        m.put("tool_call_id", toolCallId);
        m.put("content", content);
        return m;
    }

    public AgentAnswer chat(String message) {
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(msg("system", SYSTEM_PROMPT));
        messages.add(msg("user", message));

        List<String> sources = new ArrayList<>();

        for (int round = 0; round < 5; round++) {
            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", messages,
                    "tools", TOOLS
            );

            JsonNode root = callApi(body);
            JsonNode msg = root.path("choices").path(0).path("message");
            JsonNode toolCalls = msg.path("tool_calls");

            if (toolCalls.isMissingNode() || toolCalls.isEmpty()) {
                return new AgentAnswer(msg.path("content").asText(), sources);
            }

            messages.add(objectMapper.convertValue(msg, Map.class));

            for (JsonNode call : toolCalls) {
                String id   = call.path("id").asText();
                String name = call.path("function").path("name").asText();
                String args = call.path("function").path("arguments").asText();

                sources.add(name + " " + args);

                String result = executeTool(name, args);
                messages.add(toolMsg(id, result));
            }
        }

        return new AgentAnswer("这个问题太复杂了，请换个问法。", sources);
    }
    private static final List<Map<String, Object>> TOOLS = List.of(
            Map.of(
                    "type", "function",
                    "function", Map.of(
                            "name", "queryDevices",
                            "description", "查询所有传感器的当前状态和最新温湿度读数。用户问设备列表、设备状态、当前温度湿度时必须调用",
                            "parameters", Map.of(
                                    "type", "object",
                                    "properties", Map.of(),
                                    "required", List.of()
                            )
                    )
            ),
            Map.of(
                    "type", "function",
                    "function", Map.of(
                            "name", "queryAlarms",
                            "description", "查询报警记录。支持按设备编号、报警类型、时间范围筛选。用户问报警数量、报警明细、历史报警时必须调用",
                            "parameters", Map.of(
                                    "type", "object",
                                    "properties", Map.of(
                                            "deviceId", Map.of(
                                                    "type", "string",
                                                    "description", "设备编号，如 sensor_007。不传表示所有设备"),
                                            "alarmType", Map.of(
                                                    "type", "string",
                                                    "enum", List.of("TEMP", "HUM"),
                                                    "description", "报警类型：TEMP 温度，HUM 湿度"),
                                            "from", Map.of(
                                                    "type", "string",
                                                    "description", "开始时间，格式 yyyy-MM-dd HH:mm:ss"),
                                            "to", Map.of(
                                                    "type", "string",
                                                    "description", "结束时间，格式 yyyy-MM-dd HH:mm:ss"),
                                            "limit", Map.of(
                                                    "type", "integer",
                                                    "description", "最多返回多少条，默认 20")
                                    ),
                                    "required", List.of()
                            )
                    )
            )
    );
    private String executeTool(String name, String args) {
        try {
            if ("queryDevices".equals(name)) {
                return objectMapper.writeValueAsString(deviceService.listWithLatest());
            }
            if ("queryAlarms".equals(name)) {
                JsonNode a = objectMapper.readTree(args);
                QueryWrapper<Alarm> w = new QueryWrapper<>();

                if (a.hasNonNull("deviceId")) {
                    w.eq("device_id", a.get("deviceId").asText());
                }
                if (a.hasNonNull("alarmType")) {
                    w.eq("alarm_type", a.get("alarmType").asText());
                }
                if (a.hasNonNull("from")) {
                    w.ge("event_time", parseTime(a.get("from").asText()));
                }
                if (a.hasNonNull("to")) {
                    w.le("event_time", parseTime(a.get("to").asText()));
                }

                int limit = a.hasNonNull("limit") ? a.get("limit").asInt() : 20;
                w.orderByDesc("event_time").last("LIMIT " + limit);

                return objectMapper.writeValueAsString(alarmMapper.selectList(w));
            }
            return "未知工具: " + name;
        } catch (Exception e) {
            return "工具执行失败: " + e.getMessage();
        }
    }
    private JsonNode callApi(Map<String, Object> body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        try {
            String response = restTemplate.postForObject(
                    baseUrl + "/chat/completions", request, String.class);
            return objectMapper.readTree(response);
        } catch (HttpStatusCodeException e) {
            throw new RuntimeException("调用模型失败: " + e.getStatusCode()
                    + " | " + e.getResponseBodyAsString(), e);
        } catch (Exception e) {
            throw new RuntimeException("解析响应失败", e);
        }
    }
}