package com.campus.runner.modules.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class HumanServiceConversationPageQueryDTO {

    private Long pageNo = 1L;
    private Long pageSize = 10L;
    private String conversationNo;
    private Long sessionId;
    private Long userId;
    private Long orderId;
    private String orderNo;
    private String status;
    private Long agentAdminId;
    private String priority;
    private LocalDateTime beginTime;
    private LocalDateTime endTime;
}
