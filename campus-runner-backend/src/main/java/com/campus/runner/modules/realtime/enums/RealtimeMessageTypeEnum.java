package com.campus.runner.modules.realtime.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 实时消息类型。
 */
@Getter
@AllArgsConstructor
public enum RealtimeMessageTypeEnum {

    TEXT("TEXT", "文本"),
    IMAGE("IMAGE", "图片"),
    FILE("FILE", "文件"),
    LOCATION("LOCATION", "位置"),
    ORDER_CARD("ORDER_CARD", "订单卡片"),
    SYSTEM_NOTICE("SYSTEM_NOTICE", "系统通知");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return getByCode(code) != null;
    }

    public static boolean isFileMessage(String code) {
        return IMAGE.code.equals(code)
                || FILE.code.equals(code);
    }

    public static boolean isLocationMessage(String code) {
        return LOCATION.code.equals(code);
    }

    public static boolean isTextMessage(String code) {
        return TEXT.code.equals(code)
                || SYSTEM_NOTICE.code.equals(code)
                || ORDER_CARD.code.equals(code);
    }

    public static RealtimeMessageTypeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }

        for (RealtimeMessageTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }

    public static String getDesc(String code) {
        RealtimeMessageTypeEnum item = getByCode(code);
        return item == null ? "" : item.desc;
    }
}