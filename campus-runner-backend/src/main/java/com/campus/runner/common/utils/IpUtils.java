package com.campus.runner.common.utils;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.StringUtils;

/**
 * IP 工具类。
 * 作用就是：穿透层层代理（如 Nginx、云负载均衡），揪出真正发起请求的那个用户的“真实 IP 地址”。
 */
public final class IpUtils {
    private IpUtils() {}

    public static String getClientIp(HttpServletRequest request) {
        //X-Forwarded-For每经过一个代理服务器，代理服务器就会把上一个节点的 IP 追加到这个 Header 里，用逗号隔开。
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(xForwardedFor) && !"unknown".equalsIgnoreCase(xForwardedFor)) {
            // 按照逗号切割，拿到的第 0 个元素（最前面的那个），就是最初发起请求的真实用户 IP！
            return xForwardedFor.split(",")[0].trim();
        }
        //这是 Nginx 特有的一种常用配置习惯。Nginx 在接收到客户端请求时，直接把客户端的绝对 IP 赋值给 X-Real-IP 这个头。它里面通常只会有一个纯粹的 IP 地址，没有逗号拼接。
        String xRealIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(xRealIp) && !"unknown".equalsIgnoreCase(xRealIp)) {
            return xRealIp;
        }
        return request.getRemoteAddr();
    }

    /**
     * 读取登录设备信息。
     *
     * @param request HTTP 请求
     * @return 登录设备信息
     */
    public static String getLoginDevice(HttpServletRequest request) {
        String device = request.getHeader("X-Device-Id");
        if (StringUtils.hasText(device)) {
            return device;
        }
        return "UNKNOWN";
    }
}
