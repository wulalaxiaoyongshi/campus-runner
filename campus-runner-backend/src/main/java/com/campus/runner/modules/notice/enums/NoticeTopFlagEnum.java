package com.campus.runner.modules.notice.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 公告置顶标识枚举。
 */
@Getter
@AllArgsConstructor
public enum NoticeTopFlagEnum {

    NO(0, "不置顶"),
    YES(1, "置顶");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (NoticeTopFlagEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}