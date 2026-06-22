package com.campus.runner.modules.monitor.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 业务告警级别枚举。
 *
 * 级别越大，告警越严重。
 */
@Getter
@AllArgsConstructor
public enum AlertLevelEnum {

    INFO(1, "提示"),
    NORMAL(2, "一般"),
    SERIOUS(3, "严重"),
    URGENT(4, "紧急");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (AlertLevelEnum item : values()) {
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

        for (AlertLevelEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}