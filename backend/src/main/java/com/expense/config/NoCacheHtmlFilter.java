package com.expense.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 入口页（index.html 及 SPA 路由回退）禁止强缓存。
 *
 * <p>Vite 每次构建会为 chunk 生成带 hash 的文件名，旧 chunk 会被清空。
 * 若浏览器缓存了旧 index.html，点击菜单时动态 import 会请求已删除的旧 chunk 并 404，
 * 表现为页面无反应；禁用入口页缓存后刷新即可拿到最新资源清单。
 */
@Component
public class NoCacheHtmlFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        // 根路径、index.html，以及无扩展名的前端路由（SPA 回退都会返回 index.html）
        boolean htmlEntry = "/".equals(path) || "/index.html".equals(path)
                || (!path.startsWith("/api/") && !path.contains("."));
        if (htmlEntry) {
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
            response.setHeader("Pragma", "no-cache");
            response.setDateHeader("Expires", 0);
        }
        chain.doFilter(request, response);
    }
}
