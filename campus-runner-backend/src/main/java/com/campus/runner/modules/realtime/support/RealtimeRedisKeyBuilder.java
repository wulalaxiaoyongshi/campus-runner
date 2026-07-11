package com.campus.runner.modules.realtime.support;

import com.campus.runner.modules.realtime.config.RealtimeProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * P05 实时模块 Redis Key 统一生成器。
 *
 * 统一管理 Redis key 的好处：
 * 1. 避免业务代码到处拼字符串。
 * 2. 后续迁移 Redis key 前缀时只改一处。
 * 3. 方便排查线上 Redis 数据。
 */
@Component
@RequiredArgsConstructor
public class RealtimeRedisKeyBuilder {

    private final RealtimeProperties realtimeProperties;

    private String prefix() {
        return realtimeProperties
                .getPresence()
                .getRedisKeyPrefix();
    }

    /**
     * WebSocket 一次性 ticket。
     */
    public String wsTicketKey(String ticket) {
        return prefix() + "ws:ticket:" + ticket;
    }

    /**
     * ticket 签发限频。
     */
    public String wsTicketRateLimitKey(
            String loginType,
            Long userId) {

        return prefix()
                + "ws:ticket:rate:"
                + loginType
                + ":"
                + userId;
    }

    /**
     * 用户在线状态。
     */
    public String presenceKey(
            String userType,
            Long userId) {

        return prefix()
                + "presence:"
                + userType
                + ":"
                + userId;
    }

    /**
     * 跑腿员订单最新位置。
     */
    public String latestLocationKey(
            Long orderId) {

        return prefix()
                + "location:latest:order:"
                + orderId;
    }
    /**
     * 跑腿员位置上报限频 Key。
     */
    public String locationReportRateLimitKey(
            Long runnerId,
            Long orderId) {

        return prefix()
                + "location:report:rate:runner:"
                + runnerId
                + ":order:"
                + orderId;
    }
}