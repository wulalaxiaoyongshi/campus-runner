package com.campus.runner.modules.pricing.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 价格报价状态枚举。
 */
@Getter
@AllArgsConstructor
public enum PriceQuoteStatusEnum {

    VALID(1, "有效"),
    EXPIRED(2, "已过期"),
    USED(3, "已使用"),
    CANCELLED(4, "已取消");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        for (PriceQuoteStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 是否可以被订单使用。
     */
    public static boolean canUse(Integer code) {
        return VALID.code.equals(code);
    }
    public static String getDescByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (PriceQuoteStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return null;
    }
}