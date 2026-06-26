package com.campus.runner.modules.aftersales.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 售后优先级枚举。
 */
@Getter
@AllArgsConstructor
public enum AfterSalesPriorityEnum {

    LOW(1, "低"),
    NORMAL(2, "普通"),
    HIGH(3, "高"),
    URGENT(4, "紧急");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        AfterSalesPriorityEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static AfterSalesPriorityEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (AfterSalesPriorityEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}