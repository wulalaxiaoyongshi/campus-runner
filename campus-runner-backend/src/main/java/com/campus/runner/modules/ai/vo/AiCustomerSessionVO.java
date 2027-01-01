package com.campus.runner.modules.ai.vo;

import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiCustomerSessionVO {

    private Long sessionId;
    private String sessionNo;
    private String title;
    private Long userId;
    private Long orderId;
    private String entryScene;
    private String entrySceneName;
    private String status;
    private String statusName;
    private String humanStatus;
    private String humanStatusName;
    private Long lastMessageId;
    private String lastMessagePreview;
    private LocalDateTime lastMessageTime;
    private LocalDateTime closeTime;
    private Integer version;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
