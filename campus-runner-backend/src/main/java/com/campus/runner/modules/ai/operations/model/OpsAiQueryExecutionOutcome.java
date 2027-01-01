package com.campus.runner.modules.ai.operations.model;

import com.campus.runner.modules.ai.support.OpsMetricQueryResult;
import com.campus.runner.modules.ai.vo.OpsAiDataSeriesVO;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 可直接持久化到 ai_ops_query 的完整结果。
 */
@Builder
public record OpsAiQueryExecutionOutcome(
        OpsAiQueryPlan plan,
        List<OpsMetricQueryResult> metricResults,
        List<Map<String, Object>> toolCalls,
        String answer,
        Map<String, Object> filtersApplied,
        Map<String, Object> chartSpec,
        List<OpsAiDataSeriesVO> series,
        LocalDateTime dataAsOf,
        BigDecimal confidence,
        List<String> limitations,
        String modelProfileCode,
        String modelName,
        Integer promptVersion,
        Integer inputTokens,
        Integer outputTokens,
        Long latencyMs) {
}
