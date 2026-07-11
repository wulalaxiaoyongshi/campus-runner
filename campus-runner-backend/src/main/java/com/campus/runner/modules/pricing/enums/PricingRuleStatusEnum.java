package com.campus.runner.modules.pricing.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 定价规则启用状态。
 */
@Getter
@AllArgsConstructor
public enum PricingRuleStatusEnum {

    DISABLED(0, "禁用"),
    ENABLED(1, "启用");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return ENABLED.code.equals(code)
                || DISABLED.code.equals(code);
    }
}