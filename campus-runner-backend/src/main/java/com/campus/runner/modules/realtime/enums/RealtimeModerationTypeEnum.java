package com.campus.runner.modules.realtime.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 实时会话后台处置类型。
 */
@Getter
@AllArgsConstructor
public enum RealtimeModerationTypeEnum {

    MUTE("MUTE", "禁言会话"),
    UNMUTE("UNMUTE", "解除禁言"),
    CLOSE("CLOSE", "关闭会话"),
    HIDE_MESSAGE("HIDE_MESSAGE", "隐藏消息"),
    RESTORE_MESSAGE("RESTORE_MESSAGE", "恢复消息"),
    WARN("WARN", "警告");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return getByCode(code) != null;
    }

    public static RealtimeModerationTypeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }

        for (RealtimeModerationTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }

    public static String getDesc(String code) {
        RealtimeModerationTypeEnum item = getByCode(code);
        return item == null ? "" : item.desc;
    }
}