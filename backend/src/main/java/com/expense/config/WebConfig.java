package com.expense.config;

import com.expense.interceptors.LoginInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 拦截器配置。
 *
 * <p>路径约定：后端所有接口统一挂在 {@code /api} 前缀下，前端页面由同一个端口托管。
 * 这样页面路由（/login、/claim/12、/approval/todo）与接口路径（/api/claim/12、
 * /api/approval/todo/page）彻底分离，拦截器只需拦截 /api/** 即可，不会误伤页面。
 *
 * <p>【维护提示】新增 Controller 时，{@code @RequestMapping} 必须以 /api 开头，
 * 否则该接口不会被登录校验拦截。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Autowired
    private LoginInterceptor loginInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                // 只拦截接口；静态资源与 SPA 路由（均不带 /api 前缀）自动放行
                .addPathPatterns("/api/**")
                // 登录、注册无需令牌
                .excludePathPatterns("/api/user/login", "/api/user/register");
    }
}
