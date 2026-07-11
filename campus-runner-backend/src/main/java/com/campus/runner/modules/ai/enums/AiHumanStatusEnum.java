package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * AI 会话人工接管状态枚举。
 */
@Getter
@AllArgsConstructor
public enum AiHumanStatusEnum {

    NONE(0, "未接管"),
    WAITING(1, "等待人工"),
    HANDLING(2, "人工处理中"),
    CLOSED(3, "已关闭");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }
        for (AiHumanStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(Integer code) {
        for (AiHumanStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}