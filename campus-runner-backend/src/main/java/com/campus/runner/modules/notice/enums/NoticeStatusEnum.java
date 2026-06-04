package com.campus.runner.modules.notice.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 公告状态枚举。
 */
@Getter
@AllArgsConstructor
public enum NoticeStatusEnum {

    DRAFT(0, "草稿"),
    PUBLISHED(1, "已发布"),
    OFFLINE(2, "已下线");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (NoticeStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}