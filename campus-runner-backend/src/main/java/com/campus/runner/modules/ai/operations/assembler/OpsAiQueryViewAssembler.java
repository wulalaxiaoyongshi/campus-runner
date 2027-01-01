package com.campus.runner.modules.ai.operations.assembler;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.entity.AiOpsQuery;
import com.campus.runner.modules.ai.entity.AiSession;
import com.campus.runner.modules.ai.enums.OpsAiQueryStatusEnum;
import com.campus.runner.modules.ai.enums.OpsAiSessionStatusEnum;
import com.campus.runner.modules.ai.support.OpsMetricDefinition;
import com.campus.runner.modules.ai.vo.MetricDefinitionVO;
import com.campus.runner.modules.ai.vo.OpsAiDataSeriesVO;
import com.campus.runner.modules.ai.vo.OpsAiQueryHistoryVO;
import com.campus.runner.modules.ai.vo.OpsAiQueryResultVO;
import com.campus.runner.modules.ai.vo.OpsAiSessionVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class OpsAiQueryViewAssembler {

    private final ObjectMapper objectMapper;

    public MetricDefinitionVO toMetricDefinition(
            OpsMetricDefinition definition) {
        return MetricDefinitionVO.builder()
                .metricCode(definition.getMetricCode())
                .metricName(definition.getMetricName())
                .description(definition.getDescription())
                .unit(definition.getUnit())
                .supportedDimensions(
                        definition.getSupportedDimensions()
                )
                .supportedFilters(definition.getSupportedFilters())
                .dataFreshness(definition.getDataFreshness())
                .requiredPermission(definition.getRequiredPermission())
                .build();
    }

    public OpsAiSessionVO toSession(AiSession session) {
        return OpsAiSessionVO.builder()
                .sessionId(session.getId())
                .title(session.getTitle())
                .adminId(session.getAdminId())
                .status(OpsAiSessionStatusEnum.toApiCode(
                        session.getSessionStatus()
                ))
                .defaultSchoolId(session.getSchoolId())
                .defaultCampusId(session.getCampusId())
                .lastQueryTime(session.getLastMessageTime())
                .createTime(session.getCreateTime())
                .build();
    }

    public OpsAiQueryHistoryVO toHistory(AiOpsQuery query) {
        return OpsAiQueryHistoryVO.builder()
                .queryId(query.getId())
                .sessionId(query.getSessionId())
                .question(query.getQuestion())
                .answerPreview(query.getAnswerPreview())
                .status(query.getStatus())
                .latencyMs(query.getLatencyMs())
                .createTime(query.getCreateTime())
                .build();
    }

    public OpsAiQueryResultVO toResult(AiOpsQuery query) {
        if (query == null
                || !OpsAiQueryStatusEnum.SUCCESS.getCode()
                .equals(query.getStatus())) {
            throw new BusinessException(
                    com.campus.runner.modules.ai.enums.OpsAiErrorCode
                            .QUERY_STATUS_NOT_ALLOWED
            );
        }
        return OpsAiQueryResultVO.builder()
                .queryId(query.getId())
                .sessionId(query.getSessionId())
                .question(query.getQuestion())
                .answer(query.getAnswer())
                .metricsUsed(read(
                        query.getMetricsJson(),
                        new TypeReference<List<String>>() {
                        },
                        List.of()
                ))
                .filtersApplied(read(
                        query.getFiltersJson(),
                        new TypeReference<Map<String, Object>>() {
                        },
                        Map.of()
                ))
                .chartSpec(read(
                        query.getChartSpecJson(),
                        new TypeReference<Map<String, Object>>() {
                        },
                        Map.of()
                ))
                .series(read(
                        query.getSeriesJson(),
                        new TypeReference<List<OpsAiDataSeriesVO>>() {
                        },
                        List.of()
                ))
                .dataAsOf(query.getDataAsOf())
                .confidence(query.getConfidence())
                .limitations(read(
                        query.getLimitationsJson(),
                        new TypeReference<List<String>>() {
                        },
                        List.of()
                ))
                .toolCalls(read(
                        query.getToolCallsJson(),
                        new TypeReference<List<Map<String, Object>>>() {
                        },
                        List.of()
                ))
                .createTime(query.getCreateTime())
                .build();
    }

    private <T> T read(
            String json,
            TypeReference<T> type,
            T emptyValue) {
        if (!StringUtils.hasText(json)) {
            return emptyValue;
        }
        try {
            T value = objectMapper.readValue(json, type);
            return value == null ? emptyValue : value;
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "运营AI历史结果JSON损坏"
            );
        }
    }
}
