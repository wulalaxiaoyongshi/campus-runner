package com.campus.runner.modules.realtime.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 聊天消息 VO。
 */
@Data
@Builder
public class ChatMessageVO {

    private Long id;

    private String messageNo;

    private Long conversationId;

    private String conversationNo;

    private Long orderId;

    private String orderNo;

    private String senderType;

    private String senderTypeText;

    private Long senderId;

    private String senderNameSnapshot;

    private String senderAvatarSnapshot;

    private String receiverType;

    private Long receiverId;

    private String messageType;

    private String messageTypeText;

    private String content;

    private Long fileId;

    private String fileUrl;

    private String fileName;

    private BigDecimal longitude;

    private BigDecimal latitude;

    private BigDecimal accuracy;

    private String locationName;

    private String clientMessageId;

    private String messageStatus;

    private String messageStatusText;

    private String auditStatus;

    private String auditStatusText;

    private LocalDateTime recalledTime;

    private String recallReason;

    private String extraJson;

    private Boolean mine;

    private LocalDateTime createTime;
}