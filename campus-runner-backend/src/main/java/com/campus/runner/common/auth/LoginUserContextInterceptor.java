package com.campus.runner.common.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 当前用户上下文拦截器。
 *
 * 设计目标：
 * 1. 只把当前登录用户 ID 和用户类型放入 ThreadLocal。
 * 2. 不在每个请求中提前查询 roles 和 permissions。
 * 3. 权限查询交给 Sa-Token 的 StpInterfaceImpl 懒加载处理。
 * 4. 请求结束后必须清理 ThreadLocal，防止 Tomcat 线程复用导致用户串号。
 *
 * 为什么不在这里查询角色和权限：
 * 1. 很多接口只需要当前用户 ID，不需要权限列表。
 * 2. 每次请求都查角色权限会增加 Redis 或数据库压力。
 * 3. Sa-Token 在 checkPermission/checkRole 时本身会回调 StpInterfaceImpl。
 * 4. 权限判断应该按需触发，而不是每次请求都触发。
 */
@Component
public class LoginUserContextInterceptor implements HandlerInterceptor {

    /**
     * 小程序端接口前缀。
     */
    private static final String APP_API_PREFIX = "/app-api/v1/";

    /**
     * 管理端接口前缀。
     */
    private static final String ADMIN_API_PREFIX = "/admin-api/v1/";

    /**
     * 请求进入 Controller 前执行。
     *
     * 业务含义：
     * 1. 如果是管理端请求，并且 ADMIN 登录体系已登录，则写入管理员上下文。
     * 2. 如果是小程序端请求，并且 APP 登录体系已登录，则写入小程序用户上下文。
     * 3. 如果是登录接口或公开接口，没有登录态时不写上下文，直接放行。
     *
     * 注意：
     * 真正的未登录拦截，由 Sa-Token 路由拦截器负责。
     * 本拦截器只负责“已登录情况下写入上下文”。
     */
    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) {

        String path = getRequestPath(request);

        if (path.startsWith(ADMIN_API_PREFIX) && StpKit.ADMIN.isLogin()) {
            Long adminUserId = Long.valueOf(StpKit.ADMIN.getLoginId().toString());

            LoginUserContext.set(LoginUser.builder()
                    .userId(adminUserId)
                    .userType(LoginUserTypeEnum.ADMIN_USER.getCode())
                    .build());
        }

        if (path.startsWith(APP_API_PREFIX) && StpKit.APP.isLogin()) {
            Long userId = Long.valueOf(StpKit.APP.getLoginId().toString());

            LoginUserContext.set(LoginUser.builder()
                    .userId(userId)
                    .userType(LoginUserTypeEnum.APP_USER.getCode())
                    .build());
        }

        return true;
    }

    /**
     * 请求完成后执行。
     *
     * 业务含义：
     * 1. 清理当前线程中的登录用户信息。
     * 2. 防止线程复用导致用户信息串号。
     */
    @Override
    public void afterCompletion(HttpServletRequest request,
                                HttpServletResponse response,
                                Object handler,
                                Exception ex) {
        LoginUserContext.clear();
    }

    /**
     * 获取请求路径。
     *
     * 为什么优先使用 getServletPath：
     * 1. 如果项目未来配置了 server.servlet.context-path，getRequestURI 可能包含 context-path。
     * 2. getServletPath 更适合做业务路径匹配。
     *
     * @param request HTTP 请求
     * @return 请求路径
     */
    private String getRequestPath(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        if (servletPath != null && !servletPath.isBlank()) {
            return servletPath;
        }
        return request.getRequestURI();
    }
}