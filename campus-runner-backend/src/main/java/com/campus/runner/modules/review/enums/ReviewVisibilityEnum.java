package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 评价可见性枚举。
 */
@Getter
@AllArgsConstructor
public enum ReviewVisibilityEnum {

    VISIBLE(1, "可见"),
    ADMIN_HIDDEN(2, "管理员隐藏"),
    USER_DELETED(3, "用户删除");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        ReviewVisibilityEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static ReviewVisibilityEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (ReviewVisibilityEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}