package com.campus.runner.modules.log.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 管理员操作结果。
 */
@Getter
@AllArgsConstructor
public enum AdminOperationSuccessEnum {

    FAILED(0, "失败"),

    SUCCESS(1, "成功");

    private final Integer code;

    private final String desc;

    /**
     * 判断操作结果是否合法。
     */
    public static boolean isValid(Integer code) {

        if (code == null) {
            return false;
        }

        for (AdminOperationSuccessEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}