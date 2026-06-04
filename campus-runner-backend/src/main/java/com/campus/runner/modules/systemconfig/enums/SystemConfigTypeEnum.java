package com.campus.runner.modules.systemconfig.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author
 * 系统配置类型枚举。
 */
@Getter
@AllArgsConstructor
public enum SystemConfigTypeEnum {

    STRING(1, "字符串"),
    NUMBER(2, "数字"),
    BOOLEAN(3, "布尔"),
    JSON(4, "JSON");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (SystemConfigTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}