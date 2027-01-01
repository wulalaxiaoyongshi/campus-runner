package com.campus.runner.modules.ai.support;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import lombok.Getter;

/**
 * AI 投诉结果解析或校验异常，携带已脱敏、已截断的原始响应片段用于排查。
 */
@Getter
public class AiComplaintModelResultException extends BusinessException {

    private final String rawResponseExcerpt;

    public AiComplaintModelResultException(String message, String rawResponseExcerpt) {
        super(ErrorCodeEnum.AI_COMPLAINT_MODEL_RESULT_INVALID, message);
        this.rawResponseExcerpt = rawResponseExcerpt;
    }
}
