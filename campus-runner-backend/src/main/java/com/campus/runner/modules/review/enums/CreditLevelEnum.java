package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 信用等级枚举。
 *
 * 第一版等级规则：
 * S：120分及以上
 * A：90 - 119
 * B：70 - 89
 * C：50 - 69
 * D：50以下
 */
@Getter
@AllArgsConstructor
public enum CreditLevelEnum {

    S("S", "优秀"),
    A("A", "良好"),
    B("B", "正常"),
    C("C", "较低"),
    D("D", "较差");

    private final String code;
    private final String desc;

    public static String calculateLevel(Integer score) {
        int safeScore = score == null ? 100 : score;

        if (safeScore >= 120) {
            return S.code;
        }

        if (safeScore >= 90) {
            return A.code;
        }

        if (safeScore >= 70) {
            return B.code;
        }

        if (safeScore >= 50) {
            return C.code;
        }

        return D.code;
    }

    public static String getDesc(String code) {
        CreditLevelEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static CreditLevelEnum getByCode(String code) {
        if (code == null) {
            return null;
        }

        for (CreditLevelEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}