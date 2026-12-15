package com.expense.interceptors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 接口访问日志：记录 /api/** 的方法、路径、状态码与耗时。
 * 只影响已匹配到 Controller 的请求，未实现的 /api 路径（404）不经过拦截器。
 */
@Component
public class RequestLogInterceptor implements HandlerInterceptor {

    private static final Log log = LogFactory.getLog(RequestLogInterceptor.class);
    private static final String START_ATTR = RequestLogInterceptor.class.getName() + ".start";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(START_ATTR, System.currentTimeMillis());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        Object start = request.getAttribute(START_ATTR);
        long cost = start instanceof Long s ? System.currentTimeMillis() - s : 0L;
        String query = request.getQueryString();
        String target = query == null ? request.getRequestURI() : request.getRequestURI() + "?" + query;
        int status = response.getStatus();
        String line = String.format("%s %s -> %d (%d ms)", request.getMethod(), target, status, cost);

        if (ex != null || status >= 500) {
            log.error(line, ex);
        } else if (status >= 400) {
            log.warn(line);
        } else {
            log.info(line);
        }
    }
}
