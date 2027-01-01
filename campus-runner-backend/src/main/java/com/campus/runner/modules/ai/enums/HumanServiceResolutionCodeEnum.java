package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum HumanServiceResolutionCodeEnum {

    SOLVED("SOLVED", "已解决"),
    USER_LEFT("USER_LEFT", "用户离开"),
    DUPLICATE("DUPLICATE", "重复问题"),
    INVALID("INVALID", "无效问题"),
    OTHER("OTHER", "其他");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        for (HumanServiceResolutionCodeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }
}
