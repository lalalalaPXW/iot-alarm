package com.example.iot.controller;

import com.example.iot.common.ApiResponse;
import com.example.iot.common.RateLimiter;
import com.example.iot.service.AgentService;
import com.example.iot.vo.AgentAnswer;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * AI 问答接口。接收自然语言问题，交给 AgentService 调模型；带限流。
 */
@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private final AgentService agentService;
    private final RateLimiter rateLimiter;

    public AgentController(AgentService agentService, RateLimiter rateLimiter) {
        this.agentService = agentService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/chat")
    public ApiResponse<AgentAnswer> chat(@RequestBody Map<String, String> body,
                                         @RequestAttribute("userId") Long userId) {
        rateLimiter.check("agent:" + userId);
        String message = body.get("message");
        if (message == null || message.isBlank()) {
            return ApiResponse.fail(40001, "问题不能为空");
        }
        return ApiResponse.ok(agentService.chat(message));
    }
}