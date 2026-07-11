package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 知识文档状态。
 */
@Getter
@AllArgsConstructor
public enum AiKnowledgeDocumentStatusEnum {

    DRAFT(0, "草稿"),
    INDEXING(1, "索引中"),
    PUBLISHED(2, "已发布"),
    OFFLINE(3, "已下线"),
    INDEX_FAILED(4, "索引失败");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }
        for (AiKnowledgeDocumentStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(Integer code) {
        for (AiKnowledgeDocumentStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }

    public static boolean canUpdate(Integer code) {
        return DRAFT.code.equals(code)
                || PUBLISHED.code.equals(code)
                || OFFLINE.code.equals(code)
                || INDEX_FAILED.code.equals(code);
    }

    public static boolean canDelete(Integer code) {
        return DRAFT.code.equals(code)
                || INDEX_FAILED.code.equals(code);
    }

    public static boolean canPublish(Integer code) {
        return DRAFT.code.equals(code)
                || OFFLINE.code.equals(code)
                || INDEX_FAILED.code.equals(code);
    }

    public static boolean canOffline(Integer code) {
        return PUBLISHED.code.equals(code);
    }

    public static boolean canReindex(Integer code) {
        return DRAFT.code.equals(code)
                || PUBLISHED.code.equals(code)
                || OFFLINE.code.equals(code)
                || INDEX_FAILED.code.equals(code);
    }
}