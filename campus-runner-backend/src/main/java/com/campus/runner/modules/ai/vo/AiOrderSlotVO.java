package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class AiOrderSlotVO {
    private String slotName;
    private String displayName;
    private Object value;
    private String rawText;
    private BigDecimal confidence;
    private String status;
    private List<Map<String, Object>> candidates;
}
