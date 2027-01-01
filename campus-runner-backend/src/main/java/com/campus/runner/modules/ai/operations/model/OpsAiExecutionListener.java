package com.campus.runner.modules.ai.operations.model;

import com.campus.runner.modules.ai.support.OpsMetricQueryResult;

import java.util.List;
import java.util.Map;

/**
 * 非流式查询使用 NOOP；第五批 SSE 使用真实监听器。
 */
public interface OpsAiExecutionListener {

    OpsAiExecutionListener NOOP = new OpsAiExecutionListener() {
    };

    default void onPlan(OpsAiQueryPlan plan) {
    }

    default void onToolCall(Map<String, Object> toolCall) {
    }

    default void onData(OpsMetricQueryResult result) {
    }

    default void onAnalysisDelta(String text) {
    }

    default void onChart(Map<String, Object> chartSpec) {
    }
}
