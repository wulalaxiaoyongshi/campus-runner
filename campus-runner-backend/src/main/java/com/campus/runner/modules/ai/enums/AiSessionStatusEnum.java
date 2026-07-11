package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * AI 会话状态枚举。
 */
@Getter
@AllArgsConstructor
public enum AiSessionStatusEnum {

    ACTIVE(1, "进行中"),
    CLOSED(2, "已关闭"),
    ARCHIVED(3, "已归档");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }
        for (AiSessionStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(Integer code) {
        for (AiSessionStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}