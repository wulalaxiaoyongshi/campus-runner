package com.campus.runner.modules.ai.support;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * AI 接口幂等标识校验器。
 *
 * 规则：
 * 1. 请求体 requestId 必填。
 * 2. requestId 长度必须为 8～64 位。
 * 3. Header Idempotency-Key 可以不传。
 * 4. Header 未传时，直接使用请求体 requestId。
 * 5. Header 传入时，必须与请求体 requestId 一致。
 * 6. Header 和 requestId 都会先执行 trim()。
 * 7. 最终统一返回规范化后的 requestId。
 *
 * 示例一：Header 未传
 *
 * Body:
 * {
 *   "requestId": "ai-order-20260723-001"
 * }
 *
 * 最终返回：
 * ai-order-20260723-001
 *
 * 示例二：Header 与 Body 相同
 *
 * Header:
 * Idempotency-Key: ai-order-20260723-001
 *
 * Body:
 * {
 *   "requestId": "ai-order-20260723-001"
 * }
 *
 * 最终返回：
 * ai-order-20260723-001
 *
 * 示例三：Header 与 Body 不同
 *
 * Header:
 * Idempotency-Key: ai-order-20260723-001
 *
 * Body:
 * {
 *   "requestId": "ai-order-20260723-002"
 * }
 *
 * 后端抛出 PARAM_ERROR。
 */
@Component
public class AiIdempotencyKeyValidator {

    private static final int MIN_LENGTH = 8;

    private static final int MAX_LENGTH = 64;

    /**
     * 校验并解析最终业务幂等标识。
     *
     * @param headerIdempotencyKey Header 中的 Idempotency-Key，可以为 null
     * @param requestId 请求体中的 requestId，必须存在
     * @return 规范化后的 requestId
     */
    public String validateAndResolve(
            String headerIdempotencyKey,
            String requestId) {

        /*
         * requestId 是最终业务幂等标识，因此必须存在。
         */
        String normalizedRequestId =
                normalizeRequired(
                        requestId,
                        "requestId"
                );

        /*
         * Header 没有传，或者只传了空白字符串：
         * 直接使用请求体中的 requestId。
         */
        if (!StringUtils.hasText(
                headerIdempotencyKey)) {

            return normalizedRequestId;
        }

        /*
         * Header 传入后，也要执行 trim 和长度校验。
         */
        String normalizedHeader =
                normalizeRequired(
                        headerIdempotencyKey,
                        "Idempotency-Key"
                );

        /*
         * Header 与请求体不能分别携带两个不同的幂等标识。
         */
        if (!normalizedHeader.equals(
                normalizedRequestId)) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "Idempotency-Key与requestId不一致"
            );
        }

        return normalizedRequestId;
    }

    /**
     * 校验必填字符串并去除前后空格。
     */
    private String normalizeRequired(
            String value,
            String fieldName) {

        if (!StringUtils.hasText(value)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    fieldName + "不能为空"
            );
        }

        String normalized =
                value.trim();

        if (normalized.length() < MIN_LENGTH
                || normalized.length() > MAX_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    fieldName
                            + "长度必须在"
                            + MIN_LENGTH
                            + "到"
                            + MAX_LENGTH
                            + "位之间"
            );
        }

        return normalized;
    }
}