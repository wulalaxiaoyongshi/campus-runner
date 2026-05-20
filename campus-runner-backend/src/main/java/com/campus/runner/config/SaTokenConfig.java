package com.campus.runner.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaHttpMethod;
import cn.dev33.satoken.router.SaRouter;
import com.campus.runner.common.auth.LoginUserContextInterceptor;
import com.campus.runner.common.auth.StpKit;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;


/**
 * Sa-Token 认证拦截配置。
 *
 * 设计目标：
 * 1. 小程序端接口使用 APP 登录体系。
 * 2. 管理端接口使用 ADMIN 登录体系。
 * 3. 公开接口放行。
 * 4. OPTIONS 预检请求放行。
 * 5. 登录校验通过后，再注入 LoginUserContext。
 */
@Configuration
@RequiredArgsConstructor
public class SaTokenConfig implements WebMvcConfigurer {

    private final LoginUserContextInterceptor loginUserContextInterceptor;

    /**
     * 小程序端公开接口。
     *
     * 注意：
     * 这些接口不需要登录即可访问。
     */
    private static final String[] APP_PUBLIC_URLS = {
            "/app-api/v1/auth/wx-login",
            "/app-api/v1/health",
            "/app-api/v1/campus/current",
            "/app-api/v1/categories",
            "/app-api/v1/locations",
            "/app-api/v1/notices",
            "/app-api/v1/notices/**"

    };

    /**
     * 管理端公开接口。
     */
    private static final String[] ADMIN_PUBLIC_URLS = {
            "/admin-api/v1/auth/login",
            "/admin-api/v1/health",
            "/admin-api/v1/test"
    };

    /**
     * 接口文档和系统默认放行接口。
     */
    private static final String[] DOC_PUBLIC_URLS = {
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/favicon.ico",
            "/error"
    };

    @Override
    public void addInterceptors(InterceptorRegistry registry) {

        /*
         * 第一层：Sa-Token 登录认证拦截器。
         */
        registry.addInterceptor(new SaInterceptor(handle -> {

                    /*
                     * 放行 OPTIONS 预检请求。
                     *
                     * 前后端分离项目中，浏览器会先发送 OPTIONS 请求。
                     * 如果 OPTIONS 被认证拦截，前端会出现跨域预检失败。
                     */
                    SaRouter.match(SaHttpMethod.OPTIONS).stop();

                    /*
                     * 小程序端接口：
                     * 除公开接口外，都必须使用 APP 登录体系。
                     */
                    SaRouter.match("/app-api/v1/**")
                            .notMatch(APP_PUBLIC_URLS)
                            .check(r -> StpKit.APP.checkLogin());

                    /*
                     * 管理端接口：
                     * 除公开接口外，都必须使用 ADMIN 登录体系。
                     */
                    SaRouter.match("/admin-api/v1/**")
                            .notMatch(ADMIN_PUBLIC_URLS)
                            .check(r -> StpKit.ADMIN.checkLogin());

                }))
                .addPathPatterns("/**")
                .excludePathPatterns(DOC_PUBLIC_URLS);

        /*
         * 第二层：当前用户上下文拦截器。
         *
         * 这里不再配置大量白名单。
         * 因为 LoginUserContextInterceptor 内部会安全判断：
         * 1. app 路径只读 APP 登录态。
         * 2. admin 路径只读 ADMIN 登录态。
         * 3. 未登录公开接口不会写入上下文。
         */
        registry.addInterceptor(loginUserContextInterceptor)
                .addPathPatterns(
                        "/app-api/v1/**",
                        "/admin-api/v1/**"
                );
    }
}