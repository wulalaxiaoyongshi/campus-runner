package com.campus.runner.modules.dispatch.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 派单启用状态枚举。
 */
@Getter
@AllArgsConstructor
public enum DispatchEnabledStatusEnum {

    DISABLED(0, "禁用"),
    ENABLED(1, "启用");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (DispatchEnabledStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }

    public static String getDescByCode(Integer code) {
        if (code == null) {
            return "";
        }

        for (DispatchEnabledStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}