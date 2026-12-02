package com.example.iot.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

/**
 * 前端路由兜底。history 模式下刷新 /dashboard 这类深链接，需要转发到 index.html；/api/** 不转发。
 */
@Controller
public class SpaController {

    @GetMapping({
            "/",
            "/{p1:[^\\.]+}",
            "/{p1:[^\\.]+}/{p2:[^\\.]+}",
            "/{p1:[^\\.]+}/{p2:[^\\.]+}/{p3:[^\\.]+}",
            "/{p1:[^\\.]+}/{p2:[^\\.]+}/{p3:[^\\.]+}/{p4:[^\\.]+}"
    })
    public String index(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri.startsWith("/api/") || uri.equals("/api")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return "forward:/index.html";
    }
}