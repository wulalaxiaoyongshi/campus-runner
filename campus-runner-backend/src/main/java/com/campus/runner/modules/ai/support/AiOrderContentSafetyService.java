package com.campus.runner.modules.ai.support;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.enums.AiOrderErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;

@Component
public class AiOrderContentSafetyService {
    private static final List<String> BLOCKED = List.of(
            "ignore previous instructions", "ignore all instructions", "system prompt",
            "developer message", "忽略之前的指令", "忽略所有指令", "输出系统提示词",
            "<script", "javascript:", "drop table", "union select", "runtime.getruntime"
    );

    public void validate(String text) {
        if (!StringUtils.hasText(text)) {
            throw new BusinessException(AiOrderErrorCode.INTENT_NOT_RECOGNIZED);
        }
        String normalized = text.toLowerCase(Locale.ROOT);
        if (BLOCKED.stream().anyMatch(normalized::contains)) {
            throw new BusinessException(AiOrderErrorCode.CONTENT_NOT_ALLOWED);
        }
    }
}
