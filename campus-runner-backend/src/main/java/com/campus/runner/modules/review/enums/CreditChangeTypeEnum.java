package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 信用分变更类型枚举。
 */
@Getter
@AllArgsConstructor
public enum CreditChangeTypeEnum {

    REVIEW_POSITIVE(1, "评价加分"),
    REVIEW_NEGATIVE(2, "评价扣分"),
    APPEAL_CORRECTION(3, "申诉修正"),
    ADMIN_ADJUST(4, "管理员调整"),
    REVIEW_NEUTRAL(5, "评价不变更");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        CreditChangeTypeEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static CreditChangeTypeEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (CreditChangeTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}