package com.campus.runner.modules.ai.support;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.entity.OpsMetricCatalog;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.mapper.OpsMetricCatalogMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;

/**
 * 数据库驱动的运营指标目录。
 *
 * 数据库只保存 executorCode，不保存 SQL；真正执行器必须存在于 Java 白名单。
 */
@Component
@RequiredArgsConstructor
public class OpsMetricRegistry {

    public static final String ORDER_CREATED_COUNT = "ORDER_CREATED_COUNT";
    public static final String ORDER_COMPLETED_COUNT = "ORDER_COMPLETED_COUNT";
    public static final String ORDER_CANCEL_RATE = "ORDER_CANCEL_RATE";
    public static final String AVERAGE_ACCEPT_SECONDS = "AVERAGE_ACCEPT_SECONDS";
    public static final String PLATFORM_INCOME_AMOUNT = "PLATFORM_INCOME_AMOUNT";
    public static final String COMPLAINT_COUNT = "COMPLAINT_COUNT";

    private final OpsMetricCatalogMapper catalogMapper;
    private final ObjectMapper objectMapper;

    public List<OpsMetricDefinition> list() {
        return catalogMapper.selectEnabledList()
                .stream()
                .map(this::toDefinition)
                .toList();
    }

    public OpsMetricDefinition get(String metricCode) {
        String normalized = normalizeCode(metricCode);
        if (!StringUtils.hasText(normalized)) {
            return null;
        }
        OpsMetricCatalog catalog = catalogMapper.selectByMetricCode(normalized);
        return catalog == null ? null : toDefinition(catalog);
    }

    public OpsMetricDefinition requireEnabled(String metricCode) {
        OpsMetricDefinition definition = get(metricCode);
        if (definition == null) {
            throw new BusinessException(OpsAiErrorCode.METRIC_NOT_FOUND);
        }
        if (!Integer.valueOf(1).equals(definition.getEnabled())) {
            throw new BusinessException(OpsAiErrorCode.METRIC_DISABLED);
        }
        return definition;
    }

    private OpsMetricDefinition toDefinition(OpsMetricCatalog item) {
        return OpsMetricDefinition.builder()
                .id(item.getId())
                .metricCode(item.getMetricCode())
                .metricName(item.getMetricName())
                .description(item.getDescription())
                .unit(item.getUnit())
                .executorCode(item.getExecutorCode())
                .supportedDimensions(readStringList(item.getDimensionsJson()))
                .supportedFilters(readStringList(item.getFiltersJson()))
                .dataFreshness(item.getDataFreshness())
                .requiredPermission(item.getRequiredPermission())
                .maxRangeDays(item.getMaxRangeDays())
                .resultScale(item.getResultScale())
                .enabled(item.getEnabled())
                .version(item.getVersion())
                .build();
    }

    private List<String> readStringList(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            List<String> values = objectMapper.readValue(
                    json,
                    new TypeReference<List<String>>() {
                    }
            );
            return values == null ? List.of() : List.copyOf(values);
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "运营指标目录JSON配置不合法"
            );
        }
    }

    private String normalizeCode(String value) {
        return StringUtils.hasText(value)
                ? value.trim().toUpperCase(Locale.ROOT)
                : null;
    }
}
