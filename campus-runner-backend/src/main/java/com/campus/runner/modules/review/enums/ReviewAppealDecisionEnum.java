package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 评价申诉处理决定枚举。
 */
@Getter
@AllArgsConstructor
public enum ReviewAppealDecisionEnum {

    KEEP_REVIEW(1, "维持评价"),
    HIDE_REVIEW(2, "隐藏评价"),
    CREDIT_CORRECTION(3, "修正信用"),
    HIDE_AND_CREDIT_CORRECTION(4, "隐藏并修正信用");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static boolean needHideReview(Integer code) {
        return HIDE_REVIEW.code.equals(code)
                || HIDE_AND_CREDIT_CORRECTION.code.equals(code);
    }

    public static boolean needCreditCorrection(Integer code) {
        return CREDIT_CORRECTION.code.equals(code)
                || HIDE_AND_CREDIT_CORRECTION.code.equals(code);
    }

    public static String getDesc(Integer code) {
        ReviewAppealDecisionEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static ReviewAppealDecisionEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (ReviewAppealDecisionEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}