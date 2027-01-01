package com.campus.runner.modules.ai.operations.export;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.entity.AiOpsQuery;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.enums.OpsAiQueryStatusEnum;
import com.campus.runner.modules.ai.mapper.AiOpsQueryMapper;
import com.campus.runner.modules.ai.vo.OpsAiDataSeriesVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class OpsAiExportDocumentLoader {

    private final AiOpsQueryMapper queryMapper;
    private final ObjectMapper objectMapper;

    public OpsAiExportDocument load(Long queryId) {
        AiOpsQuery query = queryMapper.selectById(queryId);

        if (query == null
                || (query.getDeleted() != null
                && query.getDeleted() != 0L)) {
            throw new BusinessException(
                    OpsAiErrorCode.QUERY_NOT_FOUND
            );
        }

        if (!OpsAiQueryStatusEnum.SUCCESS
                .getCode()
                .equals(query.getStatus())) {
            throw new BusinessException(
                    OpsAiErrorCode.EXPORT_QUERY_NOT_READY
            );
        }

        return new OpsAiExportDocument(
                query.getId(),
                query.getQueryNo(),
                query.getQuestion(),
                query.getAnswer(),
                query.getStatus(),
                read(
                        query.getMetricsJson(),
                        new TypeReference<List<String>>() {
                        },
                        List.of()
                ),
                read(
                        query.getFiltersJson(),
                        new TypeReference<Map<String, Object>>() {
                        },
                        Map.of()
                ),
                read(
                        query.getSeriesJson(),
                        new TypeReference<List<OpsAiDataSeriesVO>>() {
                        },
                        List.of()
                ),
                query.getConfidence(),
                read(
                        query.getLimitationsJson(),
                        new TypeReference<List<String>>() {
                        },
                        List.of()
                ),
                query.getDataAsOf(),
                query.getCreateTime()
        );
    }

    private <T> T read(
            String json,
            TypeReference<T> type,
            T defaultValue
    ) {
        if (!StringUtils.hasText(json)) {
            return defaultValue;
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "运营AI查询结果JSON损坏，无法导出"
            );
        }
    }
}
