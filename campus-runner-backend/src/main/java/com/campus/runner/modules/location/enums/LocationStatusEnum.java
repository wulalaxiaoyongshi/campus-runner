package com.campus.runner.modules.location.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 地点状态枚举。
 */
@Getter
@AllArgsConstructor
public enum LocationStatusEnum {

    DISABLED(0, "禁用"),
    ENABLED(1, "启用");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (LocationStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}