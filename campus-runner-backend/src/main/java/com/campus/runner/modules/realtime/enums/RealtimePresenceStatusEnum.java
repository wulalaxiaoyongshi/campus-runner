package com.campus.runner.modules.realtime.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 在线状态枚举。
 */
@Getter
@AllArgsConstructor
public enum RealtimePresenceStatusEnum {

    ONLINE("ONLINE", "在线"),
    OFFLINE("OFFLINE", "离线"),
    AWAY("AWAY", "离开"),
    BUSY("BUSY", "忙碌");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return getByCode(code) != null;
    }

    public static RealtimePresenceStatusEnum getByCode(String code) {
        if (code == null) {
            return null;
        }

        for (RealtimePresenceStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }

    public static String getDesc(String code) {
        RealtimePresenceStatusEnum item = getByCode(code);
        return item == null ? "" : item.desc;
    }
}