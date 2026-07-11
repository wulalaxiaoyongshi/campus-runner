package com.campus.runner.modules.dispatch.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单推荐状态枚举。
 */
@Getter
@AllArgsConstructor
public enum RecommendationStatusEnum {

    VALID(0, "有效"),
    CLICKED(1, "已点击"),
    IGNORED(2, "已忽略"),
    ACCEPTED(3, "已接单"),
    EXPIRED(4, "已过期");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (RecommendationStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }

    public static String getDescByCode(Integer code) {
        if (code == null) {
            return "";
        }

        for (RecommendationStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}