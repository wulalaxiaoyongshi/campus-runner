package com.campus.runner.modules.ai.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiComplaintAnalysisContext {
    private String scene;
    private Long complaintId;
    private Long orderId;
    private Long schoolId;
    private Long campusId;
    private String complaintText;
    private Map<String, Object> maskedFacts;
}
