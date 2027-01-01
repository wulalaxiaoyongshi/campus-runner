package com.campus.runner.modules.ai.operations.metric;

import com.campus.runner.modules.ai.operations.context.OpsAdminContext;
import lombok.Builder;

@Builder
public record OpsMetricExecutionContext(
        Long sessionId,
        Long queryId,
        String traceId,
        OpsAdminContext admin) {
}
