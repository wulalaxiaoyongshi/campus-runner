package com.campus.runner.modules.ai.operations.metric;

import com.campus.runner.modules.ai.support.OpsMetricQueryResult;
import lombok.Builder;

import java.util.Map;

@Builder
public record OpsMetricToolExecutionResult(
        OpsMetricQueryResult result,
        Map<String, Object> toolCallSummary) {
}
