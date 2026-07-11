package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 知识文档版本状态。
 */
@Getter
@AllArgsConstructor
public enum AiKnowledgeVersionStatusEnum {

    DRAFT(0, "草稿"),
    INDEXING(1, "索引中"),
    INDEXED(2, "已索引"),
    PUBLISHED(3, "已发布"),
    INDEX_FAILED(4, "索引失败");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }
        for (AiKnowledgeVersionStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(Integer code) {
        for (AiKnowledgeVersionStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }

    public static boolean canIndex(Integer code) {
        return DRAFT.code.equals(code)
                || INDEXED.code.equals(code)
                || INDEX_FAILED.code.equals(code);
    }

    public static boolean canPublish(Integer code) {
        return INDEXED.code.equals(code)
                || DRAFT.code.equals(code)
                || INDEX_FAILED.code.equals(code);
    }
}