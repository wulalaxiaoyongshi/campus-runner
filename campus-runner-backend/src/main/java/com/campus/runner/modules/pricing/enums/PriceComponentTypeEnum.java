package com.campus.runner.modules.pricing.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 报价组成类型枚举。
 */
@Getter
@AllArgsConstructor
public enum PriceComponentTypeEnum {

    BASE_FEE(1, "基础费"),
    DISTANCE_FEE(2, "距离费"),
    TIME_FEE(3, "时间费"),
    WEIGHT_FEE(4, "重量费"),
    CATEGORY_FEE(5, "分类费"),
    DISCOUNT(6, "优惠"),
    MIN_AMOUNT_ADJUST(7, "最低价补足"),
    MAX_AMOUNT_ADJUST(8, "最高价限制");

    private final Integer code;
    private final String desc;
    public static String getDescByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (PriceComponentTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return null;
    }
}