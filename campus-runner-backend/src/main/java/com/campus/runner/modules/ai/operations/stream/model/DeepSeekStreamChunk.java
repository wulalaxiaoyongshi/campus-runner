package com.campus.runner.modules.ai.operations.stream.model;

public record DeepSeekStreamChunk(
        String text,
        String finishReason,
        Integer promptTokens,
        Integer completionTokens
) {
}
