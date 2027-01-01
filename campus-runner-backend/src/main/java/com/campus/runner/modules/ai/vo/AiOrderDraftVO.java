package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class AiOrderDraftVO {
    private Long draftId;
    private String status;
    private String originalText;
    private List<AiOrderSlotVO> slots;
    private List<String> missingSlots;
    private String clarificationQuestion;
    private Map<String, Object> normalizedOrder;
    private Long quoteId;
    private LocalDateTime expiresAt;
    private LocalDateTime createTime;
    private Long version;
}
