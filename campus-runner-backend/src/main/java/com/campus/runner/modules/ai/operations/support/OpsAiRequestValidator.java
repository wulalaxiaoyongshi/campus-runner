package com.campus.runner.modules.ai.operations.support;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class OpsAiRequestValidator {

    public String requireMatchingRequestId(
            String idempotencyKey,
            String requestId) {
        String header = normalizeRequired(idempotencyKey);
        String body = normalizeRequired(requestId);
        if (!header.equals(body)) {
            throw new BusinessException(
                    OpsAiErrorCode.REQUEST_ID_NOT_MATCH
            );
        }
        return header;
    }

    public String normalizeRequired(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(
                    OpsAiErrorCode.IDEMPOTENCY_KEY_INVALID
            );
        }
        String normalized = value.trim();
        if (normalized.length() < 8 || normalized.length() > 64) {
            throw new BusinessException(
                    OpsAiErrorCode.IDEMPOTENCY_KEY_INVALID
            );
        }
        return normalized;
    }

    public String normalizeQuestion(String value) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(
                    OpsAiErrorCode.QUERY_PLAN_INVALID,
                    "question不能为空"
            );
        }
        String normalized = value.trim().replaceAll("\\s+", " ");
        if (normalized.length() < 2 || normalized.length() > 2000) {
            throw new BusinessException(
                    OpsAiErrorCode.QUERY_PLAN_INVALID,
                    "question长度必须为2到2000位"
            );
        }
        return normalized;
    }

    public String normalizeNullableText(String value, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim();
        return normalized.length() <= maxLength
                ? normalized
                : normalized.substring(0, maxLength);
    }
}
