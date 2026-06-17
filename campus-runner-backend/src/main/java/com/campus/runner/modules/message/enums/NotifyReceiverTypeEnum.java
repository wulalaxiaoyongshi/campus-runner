package com.campus.runner.modules.message.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 站内消息接收人类型。
 */
@Getter
@AllArgsConstructor
public enum NotifyReceiverTypeEnum {

    /**
     * 小程序用户。
     */
    APP_USER(1, "小程序用户"),

    /**
     * 后台管理员。
     */
    ADMIN(2, "管理员");

    private final Integer code;

    private final String desc;

    /**
     * 判断接收人类型是否合法。
     */
    public static boolean isValid(Integer code) {

        if (code == null) {
            return false;
        }

        for (NotifyReceiverTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}