package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 信用账户状态枚举。
 */
@Getter
@AllArgsConstructor
public enum CreditAccountStatusEnum {

    FROZEN(0, "冻结"),
    NORMAL(1, "正常");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        CreditAccountStatusEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static CreditAccountStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (CreditAccountStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}