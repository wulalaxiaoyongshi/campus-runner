package com.campus.runner.modules.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RiskCaseHandleActionEnum {

    IGNORE("IGNORE", "忽略"),
    WARN("WARN", "警告"),
    LIMIT("LIMIT", "限制"),
    BLACKLIST("BLACKLIST", "加入风险名单"),
    UNLIMIT("UNLIMIT", "解除限制"),
    CLOSE("CLOSE", "关闭案件");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        for (RiskCaseHandleActionEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(String code) {
        for (RiskCaseHandleActionEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}