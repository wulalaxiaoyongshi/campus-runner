package com.campus.runner.modules.ai.operations.stream.model;

public record DeepSeekStreamUsage(
        int promptTokens,
        int completionTokens,
        String finishReason
) {
}
