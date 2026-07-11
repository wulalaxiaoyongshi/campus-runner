package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 知识文档来源类型。
 */
@Getter
@AllArgsConstructor
public enum AiKnowledgeSourceTypeEnum {

    MANUAL("MANUAL", "手动录入"),
    FILE("FILE", "文件导入"),
    OCR("OCR", "OCR结果导入");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        for (AiKnowledgeSourceTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(String code) {
        for (AiKnowledgeSourceTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}