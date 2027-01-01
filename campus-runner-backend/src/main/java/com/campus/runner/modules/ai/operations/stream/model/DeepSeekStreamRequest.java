package com.campus.runner.modules.ai.operations.stream.model;

import java.util.List;

public record DeepSeekStreamRequest(
        String endpoint,
        String apiKey,
        String model,
        List<DeepSeekStreamMessage> messages,
        Double temperature,
        Integer maxTokens
) {
}
