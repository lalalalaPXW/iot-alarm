package com.example.iot.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 前端页面不缓存
 *
 * 打包进 static 后 index.html 是固定名字，浏览器一旦缓存，
 * 后端换了新版本用户也看不到（表现为「改了没生效」）。
 * 带 hash 的 /assets/** 不在此列，它们改了名字就会重新下载。
 */
/**
 * 禁止缓存 HTML 的过滤器。
 * index.html 文件名固定，浏览器一旦缓存，后端换了版本用户也看不到；
 * 带 hash 的 /assets/** 不在此列，它们改名字就会重新下载。
 */
@Component
public class NoCacheFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (!uri.startsWith("/assets/")) {
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
            response.setHeader("Pragma", "no-cache");
        }
        chain.doFilter(request, response);
    }
}
