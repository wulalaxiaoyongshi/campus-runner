package com.campus.runner.modules.aftersales.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 售后操作人类型枚举。
 */
@Getter
@AllArgsConstructor
public enum AfterSalesOperatorTypeEnum {

    USER(1, "用户"),
    RUNNER(2, "跑腿员"),
    ADMIN(3, "管理员"),
    SYSTEM(4, "系统");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        AfterSalesOperatorTypeEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static AfterSalesOperatorTypeEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (AfterSalesOperatorTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}