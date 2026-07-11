package com.campus.runner.modules.realtime.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 消息审计状态。
 */
@Getter
@AllArgsConstructor
public enum RealtimeMessageAuditStatusEnum {

    PASS("PASS", "通过"),
    SENSITIVE("SENSITIVE", "疑似敏感"),
    HIDDEN("HIDDEN", "已隐藏");

    private final String code;
    private final String desc;

    public static String getDesc(String code) {
        if (code == null) {
            return "";
        }

        for (RealtimeMessageAuditStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}