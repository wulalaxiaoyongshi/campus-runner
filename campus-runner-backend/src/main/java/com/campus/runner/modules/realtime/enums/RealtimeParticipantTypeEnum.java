package com.campus.runner.modules.realtime.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 会话参与人类型。
 */
@Getter
@AllArgsConstructor
public enum RealtimeParticipantTypeEnum {

    USER("USER", "用户"),
    RUNNER("RUNNER", "跑腿员"),
    ADMIN("ADMIN", "管理员"),
    SYSTEM("SYSTEM", "系统");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return getByCode(code) != null;
    }

    public static RealtimeParticipantTypeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }

        for (RealtimeParticipantTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }

    public static String getDesc(String code) {
        RealtimeParticipantTypeEnum item = getByCode(code);
        return item == null ? "" : item.desc;
    }
}