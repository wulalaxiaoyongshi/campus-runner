package com.campus.runner.modules.ai.vo;

import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HumanServiceConversationVO {

    private Long conversationId;
    private String conversationNo;
    private Long sessionId;
    private String sessionNo;
    private Long userId;
    private String userName;
    private Long orderId;
    private String orderNo;
    private String status;
    private String statusName;
    private String priority;
    private String priorityName;
    private String reason;
    private String reasonName;
    private String description;
    private String summary;
    private Long agentAdminId;
    private String agentAdminName;
    private LocalDateTime firstResponseTime;
    private LocalDateTime takeoverTime;
    private LocalDateTime transferTime;
    private LocalDateTime closeTime;
    private String resolutionCode;
    private String resolution;
    private List<AiCustomerMessageVO> recentMessages;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
