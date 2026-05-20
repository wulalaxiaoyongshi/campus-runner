package com.campus.runner.config;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.util.StringUtils;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 本地开发环境 CORS 过滤器配置。
 *
 * 为什么不用 WebMvcConfigurer：
 * 1. CorsFilter 执行顺序更靠前。
 * 2. 可以优先处理 OPTIONS 预检请求。
 * 3. 可以避免请求还没进 Controller 就被 Spring CORS 拒绝。
 *
 * 注意：
 * 1. 该配置只在 dev/local 环境生效。
 * 2. 生产环境不能这样放开所有 Origin。
 */
@Slf4j
@Configuration
@Profile({"dev", "local"})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DevCorsFilterConfig implements Filter {

    @PostConstruct
    public void initLog() {
        log.info("DevCorsFilterConfig 已加载：当前环境允许本地跨域请求");
    }

    @Override
    public void doFilter(ServletRequest servletRequest,
                         ServletResponse servletResponse,
                         FilterChain filterChain) throws IOException, ServletException {

        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;

        String origin = request.getHeader("Origin");

        /*
         * 如果请求带了 Origin，就原样返回 Origin。
         * 不能在 allowCredentials=true 时返回 *，否则浏览器会拒绝。
         */
        if (StringUtils.hasText(origin)) {
            response.setHeader("Access-Control-Allow-Origin", origin);
        } else {
            response.setHeader("Access-Control-Allow-Origin", "*");
        }

        response.setHeader("Vary", "Origin");

        /*
         * 允许携带 Authorization。
         * Sa-Token 要从 Authorization 读取 Bearer Token。
         */
        response.setHeader(
                "Access-Control-Allow-Headers",
                "Origin, X-Requested-With, Content-Type, Accept, Authorization, satoken, token"
        );

        response.setHeader(
                "Access-Control-Allow-Methods",
                "GET, POST, PUT, DELETE, PATCH, OPTIONS"
        );

        response.setHeader("Access-Control-Allow-Credentials", "true");
        response.setHeader("Access-Control-Max-Age", "3600");

        /*
         * OPTIONS 是浏览器预检请求。
         * 本地开发阶段直接返回 200，不让它继续进入 Sa-Token 或 Controller。
         */
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            response.setStatus(HttpServletResponse.SC_OK);
            return;
        }

        filterChain.doFilter(request, response);
    }
}