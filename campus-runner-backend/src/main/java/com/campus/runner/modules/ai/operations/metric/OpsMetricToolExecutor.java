package com.campus.runner.modules.ai.operations.metric;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.support.OpsMetricDefinition;
import com.campus.runner.modules.ai.support.OpsMetricQueryCommand;
import com.campus.runner.modules.ai.support.OpsMetricQueryResult;
import com.campus.runner.modules.ai.support.OpsMetricRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 唯一的运营指标工具执行入口。
 */
@Component
@RequiredArgsConstructor
public class OpsMetricToolExecutor {

    private final OpsMetricRegistry metricRegistry;
    private final OpsMetricExecutorRegistry executorRegistry;
    private final OpsMetricToolGuard toolGuard;
    private final OpsMetricToolLogService logService;

    public OpsMetricToolExecutionResult execute(
            OpsMetricExecutionContext context,
            OpsMetricQueryCommand command) {

        validateContext(context);
        validateCommand(command);

        OpsMetricDefinition definition = metricRegistry.requireEnabled(command.getMetricCode());
        toolGuard.assertAllowed(context.admin(), definition.getRequiredPermission());
        validateRange(command, definition);

        Map<String, Object> maskedInput = maskedInput(command);
        String toolCallId = "OPS-" + UUID.randomUUID().toString().replace("-", "");
        Long logId = logService.createProcessing(toolCallId, context, maskedInput);
        long started = System.currentTimeMillis();

        try {
            BigDecimal rawValue = executorRegistry
                    .require(definition.getExecutorCode())
                    .execute(command);
            BigDecimal value = normalizeValue(rawValue, definition.getResultScale());
            LocalDateTime dataAsOf = LocalDateTime.now();

            OpsMetricQueryResult result = OpsMetricQueryResult.builder()
                    .metricCode(definition.getMetricCode())
                    .metricName(definition.getMetricName())
                    .unit(definition.getUnit())
                    .value(value)
                    .dataAsOf(dataAsOf)
                    .build();

            long durationMs = System.currentTimeMillis() - started;
            Map<String, Object> output = new LinkedHashMap<>();
            output.put("metricCode", result.getMetricCode());
            output.put("value", result.getValue());
            output.put("unit", result.getUnit());
            output.put("dataAsOf", result.getDataAsOf());
            logService.markSuccess(logId, context.admin().adminId(), durationMs, output);

            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("toolCallId", toolCallId);
            summary.put("toolName", OpsMetricToolGuard.TOOL_NAME);
            summary.put("metricCode", result.getMetricCode());
            summary.put("status", "SUCCESS");
            summary.put("durationMs", durationMs);

            return OpsMetricToolExecutionResult.builder()
                    .result(result)
                    .toolCallSummary(Map.copyOf(summary))
                    .build();
        } catch (RuntimeException exception) {
            long durationMs = System.currentTimeMillis() - started;
            logService.markFailed(
                    logId,
                    context.admin().adminId(),
                    durationMs,
                    exception instanceof BusinessException ? "BUSINESS_ERROR" : "SYSTEM_ERROR",
                    exception.getMessage()
            );
            if (exception instanceof BusinessException businessException) {
                throw businessException;
            }
            throw new BusinessException(
                    OpsAiErrorCode.METRIC_EXECUTE_FAILED,
                    "运营指标查询失败"
            );
        }
    }

    private void validateContext(OpsMetricExecutionContext context) {
        if (context == null
                || context.admin() == null
                || context.admin().adminId() == null
                || context.sessionId() == null
                || context.queryId() == null) {
            throw new BusinessException(OpsAiErrorCode.METRIC_EXECUTE_FAILED);
        }
    }

    private void validateCommand(OpsMetricQueryCommand command) {
        if (command == null
                || !StringUtils.hasText(command.getMetricCode())
                || command.getStartTime() == null
                || command.getEndTime() == null
                || command.getSchoolId() == null
                || command.getCampusId() == null
                || command.getSchoolId() <= 0
                || command.getCampusId() <= 0
                || !command.getStartTime().isBefore(command.getEndTime())) {
            throw new BusinessException(OpsAiErrorCode.TIME_RANGE_INVALID);
        }
    }

    private void validateRange(OpsMetricQueryCommand command,
                               OpsMetricDefinition definition) {
        long days = Duration.between(command.getStartTime(), command.getEndTime()).toDays();
        int maxRangeDays = definition.getMaxRangeDays() == null
                || definition.getMaxRangeDays() < 1
                ? 90
                : definition.getMaxRangeDays();
        if (days > maxRangeDays) {
            throw new BusinessException(OpsAiErrorCode.TIME_RANGE_TOO_LARGE);
        }
    }

    private BigDecimal normalizeValue(BigDecimal value, Integer scaleValue) {
        int scale = scaleValue == null ? 4 : Math.max(0, Math.min(scaleValue, 8));
        BigDecimal safe = value == null ? BigDecimal.ZERO : value;
        return safe.setScale(scale, RoundingMode.HALF_UP);
    }

    private Map<String, Object> maskedInput(OpsMetricQueryCommand command) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("metricCode", command.getMetricCode());
        input.put("startTime", command.getStartTime());
        input.put("endTime", command.getEndTime());
        input.put("schoolId", command.getSchoolId());
        input.put("campusId", command.getCampusId());
        return input;
    }
}
