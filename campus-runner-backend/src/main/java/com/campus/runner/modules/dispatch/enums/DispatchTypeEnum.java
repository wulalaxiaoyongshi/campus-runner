package com.campus.runner.modules.dispatch.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 派单类型枚举。
 */
@Getter
@AllArgsConstructor
public enum DispatchTypeEnum {

    AUTO("AUTO", "自动派单"),
    MANUAL("MANUAL", "人工派单"),
    RETRY("RETRY", "重试派单");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }

        for (DispatchTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }

    public static String getDescByCode(String code) {
        if (code == null || code.isBlank()) {
            return "";
        }

        for (DispatchTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}