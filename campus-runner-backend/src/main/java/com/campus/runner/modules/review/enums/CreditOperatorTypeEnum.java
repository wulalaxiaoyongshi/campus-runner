package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 信用流水操作人类型枚举。
 *
 * 对应 credit_record.operator_type：
 * 1用户，2跑腿员，3管理员，4系统。
 */
@Getter
@AllArgsConstructor
public enum CreditOperatorTypeEnum {

    USER(1, "用户"),
    RUNNER(2, "跑腿员"),
    ADMIN(3, "管理员"),
    SYSTEM(4, "系统");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        CreditOperatorTypeEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static CreditOperatorTypeEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (CreditOperatorTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}