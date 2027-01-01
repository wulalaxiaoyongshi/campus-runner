package com.campus.runner.modules.ai.operations.model;

import lombok.Builder;

@Builder
public record OpsAiPlanningResult(
        OpsAiQueryPlan plan,
        OpsAiModelCallResult modelCall) {
}
