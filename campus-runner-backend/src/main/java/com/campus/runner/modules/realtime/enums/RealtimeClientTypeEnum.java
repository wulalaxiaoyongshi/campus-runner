package com.campus.runner.modules.realtime.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 实时客户端类型。
 */
@Getter
@AllArgsConstructor
public enum RealtimeClientTypeEnum {

    WECHAT_MINI_PROGRAM("WECHAT_MINI_PROGRAM", "微信小程序"),
    ADMIN_WEB("ADMIN_WEB", "管理后台");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return getByCode(code) != null;
    }

    public static RealtimeClientTypeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }

        for (RealtimeClientTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}