package com.campus.runner.modules.realtime.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 在线状态 VO。
 */
@Data
@Builder
public class PresenceVO {

    private String userType;

    private Long userId;

    private String presenceStatus;

    private String presenceStatusText;

    private Boolean online;

    private String deviceId;

    private String clientType;

    private LocalDateTime lastSeenTime;

    private LocalDateTime expireTime;
}