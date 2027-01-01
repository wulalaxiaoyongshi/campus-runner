package com.campus.runner.modules.ai.operations.persistence;

import com.campus.runner.modules.ai.support.OpsMetricDataScope;
import lombok.Builder;

@Builder
public record OpsAiQueryClaimCommand(
        Long sessionId,
        Long adminId,
        OpsMetricDataScope scope,
        String question,
        String requestId,
        String idempotencyKey,
        String requestHash,
        Integer streamMode,
        String traceId) {
}
