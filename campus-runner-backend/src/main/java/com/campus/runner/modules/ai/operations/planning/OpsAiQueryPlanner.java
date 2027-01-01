package com.campus.runner.modules.ai.operations.planning;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.operations.model.OpsAiModelCallResult;
import com.campus.runner.modules.ai.operations.model.OpsAiPlannerModelResult;
import com.campus.runner.modules.ai.operations.model.OpsAiPlanningResult;
import com.campus.runner.modules.ai.operations.model.OpsAiQueryExecutionRequest;
import com.campus.runner.modules.ai.operations.model.OpsAiQueryPlan;
import com.campus.runner.modules.ai.operations.modelgateway.OpsAiModelGateway;
import com.campus.runner.modules.ai.operations.support.OpsAiJsonCodec;
import com.campus.runner.modules.ai.operations.support.OpsAiPromptFactory;
import com.campus.runner.modules.ai.support.OpsMetricDefinition;
import com.campus.runner.modules.ai.support.OpsMetricRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class OpsAiQueryPlanner {

    private final OpsMetricRegistry metricRegistry;
    private final OpsAiModelGateway modelGateway;
    private final OpsAiPromptFactory promptFactory;
    private final OpsAiJsonCodec jsonCodec;
    private final OpsAiPlanValidator planValidator;

    public OpsAiPlanningResult plan(OpsAiQueryExecutionRequest request) {
        List<OpsMetricDefinition> catalog = metricRegistry.list();
        if (catalog.isEmpty()) {
            throw new BusinessException(OpsAiErrorCode.METRIC_NOT_FOUND, "没有已启用的运营指标");
        }

        String userPrompt = promptFactory.plannerUserPrompt(
                request.question(),
                request.startTime(),
                request.endTime(),
                request.dataScope(),
                request.preferredChartType(),
                catalog
        );

        OpsAiModelCallResult call = modelGateway.chat(
                "PLANNER",
                promptFactory.plannerSystemPrompt(),
                userPrompt,
                OpsAiPromptFactory.PROMPT_VERSION
        );

        try {
            return toResult(call, request.preferredChartType());
        } catch (BusinessException first) {
            String repairedUserPrompt = userPrompt + "\n" +
                    promptFactory.plannerRepairPrompt(call.rawContent());
            OpsAiModelCallResult repaired = modelGateway.chat(
                    "PLANNER",
                    promptFactory.plannerSystemPrompt(),
                    repairedUserPrompt,
                    OpsAiPromptFactory.PROMPT_VERSION
            );
            try {
                return toResult(repaired, request.preferredChartType());
            } catch (BusinessException second) {
                throw new BusinessException(OpsAiErrorCode.MODEL_PLAN_FAILED, "运营AI查询规划结果无效");
            }
        }
    }

    private OpsAiPlanningResult toResult(OpsAiModelCallResult call,
                                         String preferredChartType) {
        OpsAiPlannerModelResult modelResult = jsonCodec.readObject(
                call.rawContent(),
                OpsAiPlannerModelResult.class,
                OpsAiErrorCode.MODEL_PLAN_FAILED
        );
        OpsAiQueryPlan plan = planValidator.validate(modelResult, preferredChartType);
        return OpsAiPlanningResult.builder()
                .plan(plan)
                .modelCall(call)
                .build();
    }
}
