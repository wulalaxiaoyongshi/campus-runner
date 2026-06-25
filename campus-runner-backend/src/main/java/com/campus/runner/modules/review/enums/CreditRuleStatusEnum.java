package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 信用规则状态枚举。
 */
@Getter
@AllArgsConstructor
public enum CreditRuleStatusEnum {

    DISABLED(0, "禁用"),
    ENABLED(1, "启用");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        CreditRuleStatusEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static CreditRuleStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (CreditRuleStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}