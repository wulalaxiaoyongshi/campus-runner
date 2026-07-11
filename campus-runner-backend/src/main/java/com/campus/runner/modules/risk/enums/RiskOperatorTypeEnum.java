package com.campus.runner.modules.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RiskOperatorTypeEnum {

    USER(1, "用户"),
    RUNNER(2, "跑腿员"),
    ADMIN(3, "管理员"),
    SYSTEM(4, "系统");

    private final Integer code;
    private final String desc;

    public static String getDesc(Integer code) {
        for (RiskOperatorTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}