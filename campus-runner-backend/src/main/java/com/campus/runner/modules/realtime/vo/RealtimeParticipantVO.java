package com.campus.runner.modules.realtime.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话参与人 VO。
 */
@Data
@Builder
public class RealtimeParticipantVO {

    private Long id;

    private Long conversationId;

    private String conversationNo;

    private String participantType;

    private String participantTypeText;

    private Long participantId;

    private String participantNameSnapshot;

    private String avatarUrlSnapshot;

    private Long lastReadMessageId;

    private String lastReadMessageNo;

    private LocalDateTime lastReadTime;

    private Integer unreadCount;

    private String participantStatus;

    private String participantStatusText;
}