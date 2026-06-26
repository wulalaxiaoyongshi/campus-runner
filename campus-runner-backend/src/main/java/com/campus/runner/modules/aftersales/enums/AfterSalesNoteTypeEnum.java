package com.campus.runner.modules.aftersales.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 售后备注类型枚举。
 */
@Getter
@AllArgsConstructor
public enum AfterSalesNoteTypeEnum {

    NORMAL(1, "普通备注"),
    CONCLUSION(2, "处理结论"),
    RISK(3, "风险提示");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        AfterSalesNoteTypeEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static AfterSalesNoteTypeEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (AfterSalesNoteTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}