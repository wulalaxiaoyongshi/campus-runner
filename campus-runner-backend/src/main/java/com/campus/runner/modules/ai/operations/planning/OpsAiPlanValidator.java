package com.campus.runner.modules.ai.operations.planning;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.enums.OpsAiPreferredChartTypeEnum;
import com.campus.runner.modules.ai.operations.model.OpsAiPlannerModelResult;
import com.campus.runner.modules.ai.operations.model.OpsAiQueryPlan;
import com.campus.runner.modules.ai.support.OpsMetricRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class OpsAiPlanValidator {

    private final OpsMetricRegistry metricRegistry;
    private final AiProperties aiProperties;

    public OpsAiQueryPlan validate(OpsAiPlannerModelResult modelResult,
                                   String requestedChartType) {
        if (modelResult == null || modelResult.getMetricCodes() == null) {
            throw new BusinessException(OpsAiErrorCode.QUERY_PLAN_INVALID);
        }

        Set<String> distinct = new LinkedHashSet<>();
        for (String value : modelResult.getMetricCodes()) {
            if (!StringUtils.hasText(value)) {
                continue;
            }
            String code = value.trim().toUpperCase(Locale.ROOT);
            metricRegistry.requireEnabled(code);
            distinct.add(code);
        }

        int maxMetrics = aiProperties.getOperations().getMaxMetricsPerQuery();
        if (maxMetrics <= 0) {
            maxMetrics = 6;
        }
        if (distinct.isEmpty()) {
            throw new BusinessException(OpsAiErrorCode.METRIC_NOT_MAPPED);
        }
        if (distinct.size() > maxMetrics) {
            throw new BusinessException(
                    OpsAiErrorCode.QUERY_PLAN_INVALID,
                    "单次最多查询" + maxMetrics + "个指标"
            );
        }

        String chartType = chooseChartType(requestedChartType, modelResult.getChartType());
        String focus = normalizeFocus(modelResult.getAnalysisFocus());

        return OpsAiQueryPlan.builder()
                .metricCodes(List.copyOf(distinct))
                .chartType(chartType)
                .analysisFocus(focus)
                .build();
    }

    private String chooseChartType(String requested, String modelValue) {
        String requestedNormalized = OpsAiPreferredChartTypeEnum.normalize(requested);
        if (requestedNormalized == null) {
            throw new BusinessException(OpsAiErrorCode.QUERY_PLAN_INVALID, "图表类型不合法");
        }
        if (!"AUTO".equals(requestedNormalized)) {
            return requestedNormalized;
        }
        String modelNormalized = OpsAiPreferredChartTypeEnum.normalize(modelValue);
        return modelNormalized == null ? "BAR" : modelNormalized;
    }

    private String normalizeFocus(String value) {
        if (!StringUtils.hasText(value)) {
            return "概括所选指标，并指出数据能够支持的结论和限制";
        }
        String normalized = value.trim().replaceAll("\\s+", " ");
        return normalized.length() <= 200
                ? normalized
                : normalized.substring(0, 200);
    }
}
