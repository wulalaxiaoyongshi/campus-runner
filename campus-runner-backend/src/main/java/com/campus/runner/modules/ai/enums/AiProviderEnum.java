package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * AI 模型供应商枚举。
 */
@Getter
@AllArgsConstructor
public enum AiProviderEnum {

    OPENAI("OPENAI", "OpenAI"),
    DEEPSEEK("DEEPSEEK", "DeepSeek"),
    QWEN("QWEN", "通义千问"),
    DOUBAO("DOUBAO", "豆包"),
    LOCAL("LOCAL", "本地模型");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        for (AiProviderEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(String code) {
        for (AiProviderEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}