package com.campus.runner.modules.ai.operations.metric;

import com.campus.runner.modules.ai.entity.AiToolCallLog;
import com.campus.runner.modules.ai.mapper.AiToolCallLogMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class OpsMetricToolLogService {

    private static final String SCENE = "OPS_ASSISTANT";
    private final AiToolCallLogMapper mapper;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public Long createProcessing(String toolCallId,
                                 OpsMetricExecutionContext context,
                                 Map<String, Object> maskedInput) {
        AiToolCallLog log = new AiToolCallLog();
        log.setSchoolId(maskedLong(maskedInput, "schoolId"));
        log.setCampusId(maskedLong(maskedInput, "campusId"));
        log.setToolCallId(toolCallId);
        log.setSessionId(context.sessionId());
        log.setRelatedQueryId(context.queryId());
        log.setAdminId(context.admin().adminId());
        log.setScene(SCENE);
        log.setToolName(OpsMetricToolGuard.TOOL_NAME);
        log.setInputJsonMasked(json(maskedInput));
        log.setCallStatus(0);
        log.setTraceId(context.traceId());
        log.setCreateUser(context.admin().adminId());
        log.setUpdateUser(context.admin().adminId());
        mapper.insert(log);
        return log.getId();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void markSuccess(Long logId,
                            Long adminId,
                            long durationMs,
                            Map<String, Object> maskedOutput) {
        AiToolCallLog log = mapper.selectById(logId);
        if (log == null) {
            return;
        }
        log.setResultJsonMasked(json(maskedOutput));
        log.setCallStatus(1);
        log.setDurationMs(durationMs);
        log.setErrorCode(null);
        log.setErrorMessage(null);
        log.setUpdateUser(adminId);
        mapper.updateById(log);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void markFailed(Long logId,
                           Long adminId,
                           long durationMs,
                           String errorCode,
                           String errorMessage) {
        AiToolCallLog log = mapper.selectById(logId);
        if (log == null) {
            return;
        }
        log.setCallStatus(2);
        log.setDurationMs(durationMs);
        log.setErrorCode(limit(errorCode, 64));
        log.setErrorMessage(limit(errorMessage, 512));
        log.setUpdateUser(adminId);
        mapper.updateById(log);
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JsonProcessingException exception) {
            return "{}";
        }
    }

    private Long maskedLong(Map<String, Object> map, String key) {
        Object value = map == null ? null : map.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        return value == null ? 1L : Long.valueOf(value.toString());
    }

    private String limit(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String normalized = value.replaceAll("[\r\n\t]+", " ").trim();
        return normalized.length() <= maxLength
                ? normalized
                : normalized.substring(0, maxLength);
    }
}
