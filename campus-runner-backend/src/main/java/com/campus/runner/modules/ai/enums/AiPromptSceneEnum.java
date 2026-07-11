package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * AI Prompt 使用场景枚举。
 */
@Getter
@AllArgsConstructor
public enum AiPromptSceneEnum {

    CUSTOMER_SERVICE("CUSTOMER_SERVICE", "AI客服"),
    RAG_QA("RAG_QA", "知识库问答"),
    COMPLAINT_ANALYSIS("COMPLAINT_ANALYSIS", "投诉分析"),
    ORDER_DRAFT("ORDER_DRAFT", "自然语言下单"),
    OPS_ASSISTANT("OPS_ASSISTANT", "运营助手");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        for (AiPromptSceneEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(String code) {
        for (AiPromptSceneEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}