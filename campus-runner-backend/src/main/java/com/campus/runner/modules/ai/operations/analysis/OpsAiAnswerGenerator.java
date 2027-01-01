package com.campus.runner.modules.ai.operations.analysis;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.operations.model.OpsAiAnalysisModelResult;
import com.campus.runner.modules.ai.operations.model.OpsAiAnswerResult;
import com.campus.runner.modules.ai.operations.model.OpsAiModelCallResult;
import com.campus.runner.modules.ai.operations.model.OpsAiQueryExecutionRequest;
import com.campus.runner.modules.ai.operations.model.OpsAiQueryPlan;
import com.campus.runner.modules.ai.operations.modelgateway.OpsAiModelGateway;
import com.campus.runner.modules.ai.operations.support.OpsAiJsonCodec;
import com.campus.runner.modules.ai.operations.support.OpsAiPromptFactory;
import com.campus.runner.modules.ai.support.OpsMetricQueryResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class OpsAiAnswerGenerator {

    private final OpsAiModelGateway modelGateway;
    private final OpsAiPromptFactory promptFactory;
    private final OpsAiJsonCodec jsonCodec;

    public OpsAiAnswerResult generate(OpsAiQueryExecutionRequest request,
                                      OpsAiQueryPlan plan,
                                      List<OpsMetricQueryResult> results) {
        String userPrompt = promptFactory.analysisUserPrompt(
                request.question(),
                request.startTime(),
                request.endTime(),
                request.dataScope(),
                plan,
                results
        );

        OpsAiModelCallResult call = modelGateway.chat(
                "ANALYSIS",
                promptFactory.analysisSystemPrompt(),
                userPrompt,
                OpsAiPromptFactory.PROMPT_VERSION
        );
        try {
            return toResult(call);
        } catch (BusinessException first) {
            String repairedPrompt = userPrompt + "\n" +
                    promptFactory.analysisRepairPrompt(call.rawContent());
            OpsAiModelCallResult repaired = modelGateway.chat(
                    "ANALYSIS",
                    promptFactory.analysisSystemPrompt(),
                    repairedPrompt,
                    OpsAiPromptFactory.PROMPT_VERSION
            );
            try {
                return toResult(repaired);
            } catch (BusinessException second) {
                throw new BusinessException(OpsAiErrorCode.MODEL_ANALYSIS_FAILED, "运营AI分析结果无效");
            }
        }
    }

    private OpsAiAnswerResult toResult(OpsAiModelCallResult call) {
        OpsAiAnalysisModelResult model = jsonCodec.readObject(
                call.rawContent(),
                OpsAiAnalysisModelResult.class,
                OpsAiErrorCode.MODEL_ANALYSIS_FAILED
        );
        if (model == null || !StringUtils.hasText(model.getAnswer())) {
            throw new BusinessException(OpsAiErrorCode.MODEL_ANALYSIS_FAILED, "运营AI回答为空");
        }

        String answer = model.getAnswer().trim();
        if (answer.length() > 12000) {
            answer = answer.substring(0, 12000);
        }

        BigDecimal confidence = normalizeConfidence(model.getConfidence());
        List<String> limitations = normalizeLimitations(model.getLimitations());
        limitations.add("结果仅基于本次查询时点的受控聚合指标，不包含个人敏感明细。");

        return OpsAiAnswerResult.builder()
                .answer(answer)
                .confidence(confidence)
                .limitations(List.copyOf(limitations))
                .modelCall(call)
                .build();
    }

    private BigDecimal normalizeConfidence(BigDecimal value) {
        if (value == null) {
            return new BigDecimal("0.7000");
        }
        BigDecimal normalized = value.max(BigDecimal.ZERO).min(BigDecimal.ONE);
        return normalized.setScale(4, RoundingMode.HALF_UP);
    }

    private List<String> normalizeLimitations(List<String> values) {
        List<String> result = new ArrayList<>();
        if (values == null) {
            return result;
        }
        for (String value : values) {
            if (!StringUtils.hasText(value)) {
                continue;
            }
            String normalized = value.trim().replaceAll("\\s+", " ");
            if (normalized.length() > 300) {
                normalized = normalized.substring(0, 300);
            }
            if (!result.contains(normalized) && result.size() < 10) {
                result.add(normalized);
            }
        }
        return result;
    }
}
