package com.campus.runner.modules.ai.enums;

import com.campus.runner.common.error.ErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * P15 OpenAPI error catalog. These numbers collide with legacy P09 numbers,
 * so they remain module-scoped instead of changing shipped P09 constants.
 */
@Getter
@AllArgsConstructor
public enum AiOrderErrorCode implements ErrorCode {
    INTENT_NOT_RECOGNIZED(67001, "无法识别有效下单意图"),
    CONTENT_NOT_ALLOWED(67002, "文本包含不允许的内容"),
    DRAFT_INCOMPLETE(67003, "草稿字段不完整，不能报价"),
    QUOTE_EXPIRED(67004, "报价已过期，请重新报价"),
    DRAFT_VERSION_CONFLICT(67005, "草稿版本冲突"),
    RISK_REJECTED(67006, "风险校验未通过");

    private final Integer code;
    private final String message;
}
