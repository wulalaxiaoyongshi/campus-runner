package com.campus.runner.modules.realtime.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 实时会话详情 VO。
 */
@Data
@Builder
public class RealtimeConversationDetailVO {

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

    private String muteReason;

    private Long mutedBy;

    private String mutedByName;

    private LocalDateTime mutedTime;

    private Long lastMessageId;

    private String lastMessageNo;

    private String lastMessageType;

    private String lastMessagePreview;

    private LocalDateTime lastMessageTime;

    private Integer userUnreadCount;

    private Integer runnerUnreadCount;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private List<RealtimeParticipantVO> participants;

    private List<RealtimeModerationRecordVO> moderationRecords;

    private List<ChatMessageVO> recentMessages;
}