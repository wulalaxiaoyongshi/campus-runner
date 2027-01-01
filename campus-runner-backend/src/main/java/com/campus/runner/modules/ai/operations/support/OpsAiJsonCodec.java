package com.campus.runner.modules.ai.operations.support;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 只解析模型返回的单个 JSON 对象。
 */
@Component
@RequiredArgsConstructor
public class OpsAiJsonCodec {

    private final ObjectMapper objectMapper;

    public <T> T readObject(String raw, Class<T> type, OpsAiErrorCode errorCode) {
        try {
            return objectMapper.readValue(extractObject(raw), type);
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(errorCode, "模型输出不是合法JSON对象");
        }
    }

    public String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new BusinessException(OpsAiErrorCode.QUERY_PLAN_INVALID, "运营AI JSON序列化失败");
        }
    }

    String extractObject(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new BusinessException(OpsAiErrorCode.QUERY_PLAN_INVALID, "模型输出为空");
        }
        String text = raw.trim();
        if (text.startsWith("```")) {
            int firstLine = text.indexOf('\n');
            int lastFence = text.lastIndexOf("```");
            if (firstLine >= 0 && lastFence > firstLine) {
                text = text.substring(firstLine + 1, lastFence).trim();
            }
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new BusinessException(OpsAiErrorCode.QUERY_PLAN_INVALID, "模型输出缺少JSON对象");
        }
        return text.substring(start, end + 1);
    }
}
