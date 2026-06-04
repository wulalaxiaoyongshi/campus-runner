package com.campus.runner.modules.systemconfig.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 系统配置状态枚举。
 */
@Getter
@AllArgsConstructor
public enum SystemConfigStatusEnum {

    DISABLED(0, "禁用"),
    ENABLED(1, "启用");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (SystemConfigStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}