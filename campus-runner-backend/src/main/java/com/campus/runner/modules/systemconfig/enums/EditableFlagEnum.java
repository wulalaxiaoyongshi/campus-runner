package com.campus.runner.modules.systemconfig.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 是否允许后台编辑枚举。
 */
@Getter
@AllArgsConstructor
public enum EditableFlagEnum {

    NOT_EDITABLE(0, "不允许编辑"),
    EDITABLE(1, "允许编辑");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (EditableFlagEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}