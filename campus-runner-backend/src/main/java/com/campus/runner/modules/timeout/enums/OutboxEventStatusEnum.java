package com.campus.runner.modules.timeout.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Outbox 事件状态枚举。
 */
@Getter
@AllArgsConstructor
public enum OutboxEventStatusEnum {

    WAITING(0, "待发布"),
    PUBLISHED(1, "已发布"),
    FAILED(2, "发布失败"),
    DEAD_LETTER(3, "死信"),
    CANCELLED(4, "已取消");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (OutboxEventStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }

    public static String getDesc(Integer code) {
        if (code == null) {
            return "";
        }

        for (OutboxEventStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}