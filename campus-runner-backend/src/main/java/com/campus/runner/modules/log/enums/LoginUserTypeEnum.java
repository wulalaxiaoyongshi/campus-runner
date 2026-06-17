package com.campus.runner.modules.log.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 登录用户类型。
 */
@Getter
@AllArgsConstructor
public enum LoginUserTypeEnum {

    APP_USER(1, "小程序用户"),

    ADMIN(2, "管理员");

    private final Integer code;

    private final String desc;

    public static boolean isValid(Integer code) {

        if (code == null) {
            return false;
        }

        for (LoginUserTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}