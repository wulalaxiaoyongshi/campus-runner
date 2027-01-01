package com.campus.runner.modules.ai.operations.model;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

@Builder
public record OpsAiAnswerResult(
        String answer,
        BigDecimal confidence,
        List<String> limitations,
        OpsAiModelCallResult modelCall) {
}
