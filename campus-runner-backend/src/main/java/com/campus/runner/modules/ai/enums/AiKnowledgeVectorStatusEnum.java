package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 知识切片向量状态。
 */
@Getter
@AllArgsConstructor
public enum AiKnowledgeVectorStatusEnum {

    PENDING(0, "待索引"),
    INDEXED(1, "已索引"),
    FAILED(2, "索引失败");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }
        for (AiKnowledgeVectorStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(Integer code) {
        for (AiKnowledgeVectorStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}