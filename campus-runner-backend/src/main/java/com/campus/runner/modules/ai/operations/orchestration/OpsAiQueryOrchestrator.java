package com.campus.runner.modules.ai.operations.orchestration;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.operations.analysis.OpsAiAnswerGenerator;
import com.campus.runner.modules.ai.operations.metric.OpsMetricExecutionContext;
import com.campus.runner.modules.ai.operations.metric.OpsMetricToolExecutionResult;
import com.campus.runner.modules.ai.operations.metric.OpsMetricToolExecutor;
import com.campus.runner.modules.ai.operations.model.OpsAiAnswerResult;
import com.campus.runner.modules.ai.operations.model.OpsAiExecutionListener;
import com.campus.runner.modules.ai.operations.model.OpsAiPlanningResult;
import com.campus.runner.modules.ai.operations.model.OpsAiQueryExecutionOutcome;
import com.campus.runner.modules.ai.operations.model.OpsAiQueryExecutionRequest;
import com.campus.runner.modules.ai.operations.model.OpsAiQueryPlan;
import com.campus.runner.modules.ai.operations.planning.OpsAiQueryPlanner;
import com.campus.runner.modules.ai.operations.render.OpsAiChartBuilder;
import com.campus.runner.modules.ai.operations.render.OpsAiSeriesBuilder;
import com.campus.runner.modules.ai.operations.support.OpsAiQuestionSafetyGuard;
import com.campus.runner.modules.ai.support.OpsMetricQueryCommand;
import com.campus.runner.modules.ai.support.OpsMetricQueryResult;
import com.campus.runner.modules.ai.vo.OpsAiDataSeriesVO;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * P16 核心编排器。外部模型调用不在数据库事务中执行。
 */
@Component
@RequiredArgsConstructor
public class OpsAiQueryOrchestrator {

    private final OpsAiQuestionSafetyGuard questionSafetyGuard;
    private final OpsAiQueryPlanner queryPlanner;
    private final OpsMetricToolExecutor metricToolExecutor;
    private final OpsAiAnswerGenerator answerGenerator;
    private final OpsAiSeriesBuilder seriesBuilder;
    private final OpsAiChartBuilder chartBuilder;
    private final MeterRegistry meterRegistry;

    public OpsAiQueryExecutionOutcome execute(OpsAiQueryExecutionRequest request) {
        return execute(request, OpsAiExecutionListener.NOOP);
    }

    public OpsAiQueryExecutionOutcome execute(
            OpsAiQueryExecutionRequest request,
            OpsAiExecutionListener listener) {

        validateRequest(request);
        OpsAiExecutionListener safeListener = listener == null
                ? OpsAiExecutionListener.NOOP
                : listener;
        String question = questionSafetyGuard.validateAndNormalize(request.question());
        OpsAiQueryExecutionRequest normalized = copyWithQuestion(request, question);

        long started = System.currentTimeMillis();
        meterRegistry.counter("campus_ai_ops_queries_total").increment();
        try {
            OpsAiPlanningResult planning = queryPlanner.plan(normalized);
            OpsAiQueryPlan plan = planning.plan();
            safeListener.onPlan(plan);

            List<OpsMetricQueryResult> results = new ArrayList<>();
            List<Map<String, Object>> toolCalls = new ArrayList<>();
            LocalDateTime dataAsOf = null;

            OpsMetricExecutionContext executionContext = OpsMetricExecutionContext.builder()
                    .sessionId(normalized.sessionId())
                    .queryId(normalized.queryId())
                    .traceId(normalized.traceId())
                    .admin(normalized.admin())
                    .build();

            for (String metricCode : plan.getMetricCodes()) {
                OpsMetricQueryCommand command = OpsMetricQueryCommand.builder()
                        .metricCode(metricCode)
                        .startTime(normalized.startTime())
                        .endTime(normalized.endTime())
                        .schoolId(normalized.dataScope().getSchoolId())
                        .campusId(normalized.dataScope().getCampusId())
                        .build();

                OpsMetricToolExecutionResult execution = metricToolExecutor.execute(
                        executionContext,
                        command
                );
                results.add(execution.result());
                toolCalls.add(execution.toolCallSummary());
                safeListener.onToolCall(execution.toolCallSummary());
                safeListener.onData(execution.result());

                if (execution.result().getDataAsOf() != null
                        && (dataAsOf == null || execution.result().getDataAsOf().isAfter(dataAsOf))) {
                    dataAsOf = execution.result().getDataAsOf();
                }
            }

            OpsAiAnswerResult answer = answerGenerator.generate(normalized, plan, results);
            safeListener.onAnalysisDelta(answer.answer());

            List<OpsAiDataSeriesVO> series = seriesBuilder.build(results);
            Map<String, Object> chartSpec = chartBuilder.build(plan, series);
            safeListener.onChart(chartSpec);

            int inputTokens = safeInt(planning.modelCall().inputTokens())
                    + safeInt(answer.modelCall().inputTokens());
            int outputTokens = safeInt(planning.modelCall().outputTokens())
                    + safeInt(answer.modelCall().outputTokens());
            long latency = System.currentTimeMillis() - started;

            meterRegistry.counter("campus_ai_ops_queries_success_total").increment();
            meterRegistry.timer("campus_ai_ops_query_latency").record(Duration.ofMillis(latency));
            meterRegistry.counter("campus_ai_ops_input_tokens_total").increment(inputTokens);
            meterRegistry.counter("campus_ai_ops_output_tokens_total").increment(outputTokens);

            return OpsAiQueryExecutionOutcome.builder()
                    .plan(plan)
                    .metricResults(List.copyOf(results))
                    .toolCalls(List.copyOf(toolCalls))
                    .answer(answer.answer())
                    .filtersApplied(filters(normalized))
                    .chartSpec(chartSpec)
                    .series(series)
                    .dataAsOf(dataAsOf == null ? LocalDateTime.now() : dataAsOf)
                    .confidence(answer.confidence())
                    .limitations(answer.limitations())
                    .modelProfileCode(answer.modelCall().modelProfileCode())
                    .modelName(answer.modelCall().modelName())
                    .promptVersion(Math.max(
                            safeInt(planning.modelCall().promptVersion()),
                            safeInt(answer.modelCall().promptVersion())
                    ))
                    .inputTokens(inputTokens)
                    .outputTokens(outputTokens)
                    .latencyMs(latency)
                    .build();
        } catch (RuntimeException exception) {
            meterRegistry.counter("campus_ai_ops_queries_fail_total").increment();
            throw exception;
        }
    }

    private void validateRequest(OpsAiQueryExecutionRequest request) {
        if (request == null
                || request.sessionId() == null
                || request.queryId() == null
                || request.startTime() == null
                || request.endTime() == null
                || !request.startTime().isBefore(request.endTime())
                || request.dataScope() == null
                || request.dataScope().getSchoolId() == null
                || request.dataScope().getCampusId() == null
                || request.admin() == null
                || request.admin().adminId() == null) {
            throw new BusinessException(OpsAiErrorCode.QUERY_PLAN_INVALID);
        }
    }

    private OpsAiQueryExecutionRequest copyWithQuestion(
            OpsAiQueryExecutionRequest request,
            String question) {
        return OpsAiQueryExecutionRequest.builder()
                .sessionId(request.sessionId())
                .queryId(request.queryId())
                .question(question)
                .startTime(request.startTime())
                .endTime(request.endTime())
                .dataScope(request.dataScope())
                .preferredChartType(request.preferredChartType())
                .traceId(request.traceId())
                .admin(request.admin())
                .build();
    }

    private Map<String, Object> filters(OpsAiQueryExecutionRequest request) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("beginTime", request.startTime());
        values.put("endTime", request.endTime());
        values.put("schoolId", request.dataScope().getSchoolId());
        values.put("campusId", request.dataScope().getCampusId());
        return Map.copyOf(values);
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : Math.max(0, value);
    }
}
