package com.campus.runner.modules.timeout.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单超时规则状态枚举。
 */
@Getter
@AllArgsConstructor
public enum OrderTimeoutRuleStatusEnum {

    DISABLED(0, "禁用"),
    ENABLED(1, "启用");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (OrderTimeoutRuleStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }

    public static String getDesc(Integer code) {
        if (code == null) {
            return "";
        }

        for (OrderTimeoutRuleStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}