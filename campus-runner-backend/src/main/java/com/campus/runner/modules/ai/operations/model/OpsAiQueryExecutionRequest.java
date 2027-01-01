package com.campus.runner.modules.ai.operations.model;

import com.campus.runner.modules.ai.operations.context.OpsAdminContext;
import com.campus.runner.modules.ai.support.OpsMetricDataScope;
import lombok.Builder;

import java.time.LocalDateTime;

/**
 * 查询编排器的可信服务端输入。
 */
@Builder
public record OpsAiQueryExecutionRequest(
        Long sessionId,
        Long queryId,
        String question,
        LocalDateTime startTime,
        LocalDateTime endTime,
        OpsMetricDataScope dataScope,
        String preferredChartType,
        String traceId,
        OpsAdminContext admin) {
}
