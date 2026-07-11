package com.campus.runner.modules.pricing.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 定价计算方式枚举。
 */
@Getter
@AllArgsConstructor
public enum PricingCalculationTypeEnum {

    /**
     * 固定金额。
     *
     * 例如：基础费 3 元、夜间加价 2 元。
     */
    FIXED_AMOUNT(1, "固定金额"),

    /**
     * 每公里金额。
     *
     * 例如：每公里 1 元。
     */
    PER_KM(2, "每公里"),

    /**
     * 每公斤金额。
     *
     * 例如：每公斤 0.5 元。
     */
    PER_KG(3, "每公斤"),

    /**
     * 百分比。
     *
     * 例如：高峰期加价 10%，calculationValue = 0.1000。
     */
    PERCENTAGE(4, "百分比");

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

        for (PricingCalculationTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return null;
    }
}