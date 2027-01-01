package com.campus.runner.modules.ai.operations.model;

import lombok.Builder;

/**
 * 单次模型调用元数据。
 */
@Builder
public record OpsAiModelCallResult(
        String rawContent,
        String modelProfileCode,
        String modelName,
        Integer promptVersion,
        Integer inputTokens,
        Integer outputTokens,
        Long latencyMs) {
}
