package com.expense.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;

/**
 * 单端口托管前端页面。
 *
 * <p>前端构建产物输出到 {@code classpath:/static/}，因此 {@code server.port} 配置的端口
 * 既是接口端口，也是页面入口（如 port=3000 → 浏览器访问 http://localhost:3000）。
 *
 * <p>Vue Router 使用 history 模式，直接访问 /login、/claim/12 等地址时容器找不到对应文件，
 * 这里统一回退到 index.html，交由前端路由接管。
 * 控制器（Controller）优先级高于资源处理器，故 /user/login 等接口不受影响。
 */
@Configuration
public class SpaResourceConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        // 1) 真实存在的静态文件（index.html、assets/*.js/css、favicon …）直接返回
                        Resource requested = location.createRelative(resourcePath);
                        if (requested.exists() && requested.isReadable()) {
                            return requested;
                        }
                        // 2) 接口路径不回退：未实现的接口应返回 404，不能变成 HTML 200
                        if (resourcePath.startsWith("api/")) {
                            return null;
                        }
                        // 3) 带扩展名的缺失文件保持 404，避免把 HTML 当作 js/css 返回
                        if (resourcePath.contains(".")) {
                            return null;
                        }
                        // 4) 其余无扩展名路径视为前端路由，回退到入口页
                        return new ClassPathResource("/static/index.html");
                    }
                });
    }
}
