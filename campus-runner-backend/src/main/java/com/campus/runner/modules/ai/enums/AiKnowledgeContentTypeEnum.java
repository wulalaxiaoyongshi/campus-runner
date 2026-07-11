package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 知识文档内容类型。
 */
@Getter
@AllArgsConstructor
public enum AiKnowledgeContentTypeEnum {

    PLAIN_TEXT("PLAIN_TEXT", "纯文本"),
    MARKDOWN("MARKDOWN", "Markdown"),
    TXT("TXT", "TXT文件"),
    PDF("PDF", "PDF文件"),
    WORD("WORD", "Word文件"),
    OCR_TEXT("OCR_TEXT", "OCR文本");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        for (AiKnowledgeContentTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(String code) {
        for (AiKnowledgeContentTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}