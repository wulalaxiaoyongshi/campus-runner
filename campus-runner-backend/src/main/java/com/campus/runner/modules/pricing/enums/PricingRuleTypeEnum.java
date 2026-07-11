package com.campus.runner.modules.pricing.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 定价规则类型枚举。
 */
@Getter
@AllArgsConstructor
public enum PricingRuleTypeEnum {

    BASE_PRICE(1, "基础价"),
    DISTANCE_SURCHARGE(2, "距离加价"),
    TIME_SURCHARGE(3, "时间加价"),
    WEIGHT_SURCHARGE(4, "重量加价"),
    CATEGORY_SURCHARGE(5, "分类加价"),
    DISCOUNT(6, "优惠");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return Arrays.stream(values())
                .anyMatch(item -> item.code.equals(code));
    }
    public static String getDescByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (PricingRuleTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return null;
    }
}