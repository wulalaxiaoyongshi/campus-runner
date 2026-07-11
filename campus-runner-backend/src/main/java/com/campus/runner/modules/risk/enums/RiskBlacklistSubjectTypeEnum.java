package com.campus.runner.modules.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RiskBlacklistSubjectTypeEnum {

    USER(1, "用户"),
    RUNNER(2, "跑腿员"),
    DEVICE(3, "设备"),
    PHONE(4, "手机号");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }
        for (RiskBlacklistSubjectTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(Integer code) {
        for (RiskBlacklistSubjectTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}