package com.campus.runner.modules.notice.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 公告类型枚举。
 */
@Getter
@AllArgsConstructor
public enum NoticeTypeEnum {

    NORMAL(1, "普通公告"),
    SYSTEM(2, "系统通知"),
    RULE(3, "规则说明"),
    ACTIVITY(4, "活动公告");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (NoticeTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}