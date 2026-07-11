package com.campus.runner.modules.realtime.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * WebSocket 一次性凭证响应。
 */
@Data
@Builder
public class WebSocketTicketVO {

    private String ticket;

    private String wsUrl;

    private String wsPath;

    private Integer expireSeconds;

    private LocalDateTime expireTime;

    private String clientType;

    private String deviceId;
}