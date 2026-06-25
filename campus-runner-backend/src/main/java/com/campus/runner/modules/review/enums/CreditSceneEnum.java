package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 信用规则场景枚举。
 */
@Getter
@AllArgsConstructor
public enum CreditSceneEnum {

    ORDER_REVIEW("ORDER_REVIEW", "订单评价"),
    REVIEW_APPEAL("REVIEW_APPEAL", "评价申诉"),
    ADMIN_ADJUST("ADMIN_ADJUST", "管理员调整");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return getByCode(code) != null;
    }

    public static String getDesc(String code) {
        CreditSceneEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static CreditSceneEnum getByCode(String code) {
        if (code == null) {
            return null;
        }

        for (CreditSceneEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}