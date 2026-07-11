package com.campus.runner.modules.realtime.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * WebSocket 一次性 ticket 的 Redis 载荷。
 *
 * 注意：
 * 1. ticket 不落 MySQL。
 * 2. ticket 存 Redis。
 * 3. 握手成功后立刻删除，实现一次性使用。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RealtimeWsTicketPayload {

    /**
     * APP / ADMIN。
     */
    private String loginType;

    /**
     * USER / ADMIN。
     */
    private String userType;

    /**
     * App 用户 ID 或 Admin 用户 ID。
     */
    private Long userId;

    /**
     * 用户展示名快照。
     */
    private String displayName;

    /**
     * 头像 URL。
     */
    private String avatarUrl;

    /**
     * 客户端类型：
     * WECHAT_MINI_PROGRAM / ADMIN_WEB。
     */
    private String clientType;

    /**
     * 设备 ID。
     */
    private String deviceId;

    private LocalDateTime issuedAt;

    private LocalDateTime expireTime;
}