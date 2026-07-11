package com.campus.runner.modules.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RiskRuleCategoryEnum {

    ORDER("ORDER", "订单"),
    PAYMENT("PAYMENT", "支付退款"),
    DEVICE("DEVICE", "设备"),
    ACCOUNT("ACCOUNT", "账号"),
    COMPLAINT("COMPLAINT", "投诉");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        for (RiskRuleCategoryEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(String code) {
        for (RiskRuleCategoryEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}