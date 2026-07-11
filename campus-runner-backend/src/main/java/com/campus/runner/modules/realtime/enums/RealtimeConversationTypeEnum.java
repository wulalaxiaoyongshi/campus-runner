package com.campus.runner.modules.realtime.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 实时会话类型。
 */
@Getter
@AllArgsConstructor
public enum RealtimeConversationTypeEnum {

    ORDER("ORDER", "订单会话"),
    AI_CUSTOMER_SERVICE("AI_CUSTOMER_SERVICE", "AI智能客服"),
    HUMAN_SERVICE("HUMAN_SERVICE", "人工客服");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return getByCode(code) != null;
    }

    public static RealtimeConversationTypeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }

        for (RealtimeConversationTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }

    public static String getDesc(String code) {
        RealtimeConversationTypeEnum item = getByCode(code);
        return item == null ? "" : item.desc;
    }
}