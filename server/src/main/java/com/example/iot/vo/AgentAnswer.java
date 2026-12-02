package com.example.iot.vo;

import lombok.Data;

import java.util.List;

/**
 * AI 回答的返回体：answer 是正文，sources 是它调用过的工具（用于在页面上展示「它查了什么」）。
 */
@Data
public class AgentAnswer {

    private String answer;
    private List<String> sources;

    public AgentAnswer(String answer, List<String> sources) {
        this.answer = answer;
        this.sources = sources;
    }
}
