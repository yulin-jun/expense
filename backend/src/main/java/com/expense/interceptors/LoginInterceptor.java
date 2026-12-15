package com.expense.interceptors;

import com.expense.utils.JwtUtil;
import com.expense.utils.ThreadLocalUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;

@Component
public class LoginInterceptor implements HandlerInterceptor {

    private static final Log log = LogFactory.getLog(LoginInterceptor.class);

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 处理预检请求
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true; // 对OPTIONS预检请求直接放行
        }

        String token = request.getHeader("Authorization");
        if (token == null || token.isBlank()) {
            log.warn("未登录访问：" + request.getMethod() + " " + request.getRequestURI());
            response.setStatus(401);
            return false;
        }
        try {
            Map<String, Object> claims = JwtUtil.parseToken(token);
            //把业务数据存储到ThreadLocal中
            ThreadLocalUtil.set(claims);
            return true;
        } catch (Exception e) {
            // 只记录原因，不输出令牌内容
            log.warn("令牌无效或已过期：" + request.getMethod() + " " + request.getRequestURI()
                    + "，原因：" + e.getMessage());
            response.setStatus(401);
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        ThreadLocalUtil.remove();
    }
}
