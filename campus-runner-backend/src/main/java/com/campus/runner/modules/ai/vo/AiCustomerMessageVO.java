package com.campus.runner.modules.ai.vo;

import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiCustomerMessageVO {

    private Long messageId;
    private Long sessionId;
    private String role;
    private String roleName;
    private Long senderId;
    private String senderName;
    private String contentType;
    private String content;
    private List<Long> fileIds;
    private String messageStatus;
    private String messageStatusName;
    private List<Map<String, Object>> citations;
    private List<Map<String, Object>> toolCalls;
    private List<String> suggestedQuestions;
    private Integer tokenCount;
    private Long latencyMs;
    private String errorMessage;
    private LocalDateTime createTime;
}
