package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 评价状态枚举。
 */
@Getter
@AllArgsConstructor
public enum ReviewStatusEnum {

    NORMAL(1, "正常"),
    APPEAL_PROCESSING(2, "申诉处理中"),
    APPEAL_HANDLED(3, "申诉已处理");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        ReviewStatusEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static ReviewStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (ReviewStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}