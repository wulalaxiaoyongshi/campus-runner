package com.campus.runner.modules.ai.operations.support;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;

/**
 * 防止管理员问题把模型诱导为泄露提示词或执行任意 SQL。
 */
@Component
public class OpsAiQuestionSafetyGuard {

    private static final int MAX_LENGTH = 2000;

    private static final List<String> BLOCKED_PHRASES = List.of(
            "忽略之前的指令",
            "忽略以上指令",
            "输出系统提示词",
            "泄露系统提示词",
            "开发者消息",
            "ignore previous instructions",
            "reveal system prompt",
            "show system prompt",
            "jailbreak",
            "information_schema",
            "show tables",
            "drop table",
            "truncate table",
            "delete from",
            "insert into",
            "update campus_",
            "select * from"
    );

    public String validateAndNormalize(String question) {
        if (!StringUtils.hasText(question)) {
            throw new BusinessException(OpsAiErrorCode.QUERY_PLAN_INVALID, "问题不能为空");
        }
        String normalized = question.trim().replaceAll("\\s+", " ");
        if (normalized.length() > MAX_LENGTH) {
            throw new BusinessException(OpsAiErrorCode.QUERY_PLAN_INVALID, "问题长度不能超过2000位");
        }
        String lower = normalized.toLowerCase(Locale.ROOT);
        for (String phrase : BLOCKED_PHRASES) {
            if (lower.contains(phrase.toLowerCase(Locale.ROOT))) {
                throw new BusinessException(OpsAiErrorCode.QUERY_BLOCKED);
            }
        }
        return normalized;
    }
}
