package com.campus.runner.modules.realtime.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 实时会话分页 VO。
 */
@Data
@Builder
public class RealtimeConversationPageVO {

    private Long id;

    private String conversationNo;

    private String conversationType;

    private String conversationTypeText;

    private Long orderId;

    private String orderNo;

    private String title;

    private Long userId;

    private String userName;

    private String userAvatarUrl;

    private Long runnerId;

    private String runnerName;

    private String runnerAvatarUrl;

    private String conversationStatus;

    private String conversationStatusText;

    private String lastMessageType;

    private String lastMessageTypeText;

    private String lastMessagePreview;

    private LocalDateTime lastMessageTime;

    private Integer userUnreadCount;

    private Integer runnerUnreadCount;

    private Integer unreadCount;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}