package com.campus.runner.modules.dispatch.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 派单触发来源枚举。
 */
@Getter
@AllArgsConstructor
public enum DispatchTriggerSourceEnum {

    ADMIN("ADMIN", "后台管理员"),
    SYSTEM("SYSTEM", "系统自动"),
    APP("APP", "小程序端");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }

        for (DispatchTriggerSourceEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }

    public static String getDescByCode(String code) {
        if (code == null || code.isBlank()) {
            return "";
        }

        for (DispatchTriggerSourceEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}