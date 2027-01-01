package com.campus.runner.modules.ai.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiComplaintAnalysisOutcome {
    private AiComplaintModelResult result;
    private List<Map<String, Object>> ragSources;
    private String modelProfileCode;
    private String modelName;
    private Integer inputTokens;
    private Integer outputTokens;
    private Long latencyMs;
}
