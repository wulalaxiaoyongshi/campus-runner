package com.campus.runner.modules.category.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 分类状态枚举。
 * @author cjy
 */
@Getter
@AllArgsConstructor
public enum CategoryStatusEnum {

    DISABLED(0, "禁用"),
    ENABLED(1, "启用");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (CategoryStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}