package com.campus.runner.modules.realtime.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 实时消息状态。
 */
@Getter
@AllArgsConstructor
public enum RealtimeMessageStatusEnum {

    NORMAL("NORMAL", "正常"),
    RECALLED("RECALLED", "已撤回"),
    DELETED("DELETED", "已删除");

    private final String code;
    private final String desc;

    public static boolean canRecall(String code) {
        return NORMAL.code.equals(code);
    }

    public static String getDesc(String code) {
        if (code == null) {
            return "";
        }

        for (RealtimeMessageStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}