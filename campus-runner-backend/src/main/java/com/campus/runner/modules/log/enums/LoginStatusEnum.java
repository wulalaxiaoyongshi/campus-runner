package com.campus.runner.modules.log.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 登录结果状态。
 */
@Getter
@AllArgsConstructor
public enum LoginStatusEnum {

    FAILED(0, "失败"),

    SUCCESS(1, "成功");

    private final Integer code;

    private final String desc;

    public static boolean isValid(Integer code) {

        if (code == null) {
            return false;
        }

        for (LoginStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}