package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 评价角色枚举。
 */
@Getter
@AllArgsConstructor
public enum ReviewRoleEnum {

    USER(1, "用户"),
    RUNNER(2, "跑腿员");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        ReviewRoleEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static ReviewRoleEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (ReviewRoleEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}