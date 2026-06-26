package com.campus.runner.modules.aftersales.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 售后备注可见性枚举。
 */
@Getter
@AllArgsConstructor
public enum AfterSalesNoteVisibilityEnum {

    ADMIN_ONLY(0, "仅后台可见"),
    USER_VISIBLE(1, "用户可见");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        AfterSalesNoteVisibilityEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static AfterSalesNoteVisibilityEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (AfterSalesNoteVisibilityEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}