package com.campus.runner.modules.message.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 站内消息阅读状态。
 */
@Getter
@AllArgsConstructor
public enum NotifyReadStatusEnum {

    /**
     * 消息尚未阅读。
     */
    UNREAD(0, "未读"),

    /**
     * 消息已经阅读。
     */
    READ(1, "已读");

    private final Integer code;

    private final String desc;

    public static boolean isValid(Integer code) {

        if (code == null) {
            return false;
        }

        for (NotifyReadStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}