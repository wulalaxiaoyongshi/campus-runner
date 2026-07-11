package com.campus.runner.modules.realtime.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * WebSocket 已认证主体。
 *
 * 这个对象会放入 WebSocketSession.attributes。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RealtimeWsPrincipal {

    public static final String SESSION_ATTRIBUTE_KEY =
            "REALTIME_WS_PRINCIPAL";

    /**
     * APP / ADMIN。
     */
    private String loginType;

    /**
     * USER / ADMIN。
     */
    private String userType;

    /**
     * 用户 ID。
     */
    private Long userId;

    private String displayName;

    private String avatarUrl;

    private String clientType;

    private String deviceId;

    private String ticket;
}