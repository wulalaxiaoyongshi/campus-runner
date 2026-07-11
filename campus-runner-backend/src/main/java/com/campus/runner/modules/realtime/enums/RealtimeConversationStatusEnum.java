package com.campus.runner.modules.realtime.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 实时会话状态。
 */
@Getter
@AllArgsConstructor
public enum RealtimeConversationStatusEnum {

    ACTIVE("ACTIVE", "正常"),
    MUTED("MUTED", "已禁言"),
    CLOSED("CLOSED", "已关闭"),
    ARCHIVED("ARCHIVED", "已归档");

    private final String code;
    private final String desc;

    public static boolean canSendMessage(String code) {
        return ACTIVE.code.equals(code);
    }

    public static boolean canModerate(String code) {
        return ACTIVE.code.equals(code)
                || MUTED.code.equals(code);
    }

    public static boolean isClosed(String code) {
        return CLOSED.code.equals(code)
                || ARCHIVED.code.equals(code);
    }

    public static boolean isValid(String code) {
        return getByCode(code) != null;
    }

    public static RealtimeConversationStatusEnum getByCode(String code) {
        if (code == null) {
            return null;
        }

        for (RealtimeConversationStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }

    public static String getDesc(String code) {
        RealtimeConversationStatusEnum item = getByCode(code);
        return item == null ? "" : item.desc;
    }
}