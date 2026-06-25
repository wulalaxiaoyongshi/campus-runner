package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 评价申诉状态枚举。
 */
@Getter
@AllArgsConstructor
public enum ReviewAppealStatusEnum {

    PENDING(0, "待处理"),
    PROCESSING(1, "处理中"),
    APPROVED(2, "通过"),
    REJECTED(3, "驳回"),
    CANCELLED(4, "取消");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static boolean canHandle(Integer code) {
        return PENDING.code.equals(code)
                || PROCESSING.code.equals(code);
    }

    public static boolean isFinished(Integer code) {
        return APPROVED.code.equals(code)
                || REJECTED.code.equals(code)
                || CANCELLED.code.equals(code);
    }

    public static String getDesc(Integer code) {
        ReviewAppealStatusEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static ReviewAppealStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (ReviewAppealStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}