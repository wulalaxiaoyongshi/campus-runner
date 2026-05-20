package com.campus.runner.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置。
 *
 * 当前主要用于开发环境跨域。
 *
 * 生产环境建议：
 * 1. Vue 管理端和后端接口尽量走同一个域名，由 Nginx 转发。
 * 2. 如果必须跨域，allowedOrigins 不要写 "*"，要写明确域名。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {

        registry.addMapping("/**")
                /*
                 * 开发环境允许的前端地址。
                 * 后续你可以根据实际情况加上微信开发者工具、本地 Vue 地址。
                 */
                .allowedOrigins(
                        "http://localhost:5173",
                        "http://127.0.0.1:5173"
                )
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Authorization")
                .allowCredentials(false)
                .maxAge(3600);
    }
}