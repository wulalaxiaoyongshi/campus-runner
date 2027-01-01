package com.campus.runner.modules.ai.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class AiOrderParseOutcome {
    private AiOrderIntentModelResult semantic;
    private String modelProfileCode;
    private String modelName;
    private Integer promptVersion;
    private Integer inputTokens;
    private Integer outputTokens;
    private Long latencyMs;
}
