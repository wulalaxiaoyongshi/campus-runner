package com.campus.runner.modules.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RiskRuleStatusEnum {

    DISABLED(0, "未启用"),
    ENABLED(1, "启用"),
    STOPPED(2, "停用");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }
        for (RiskRuleStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(Integer code) {
        for (RiskRuleStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}