package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 取消原因类型枚举。
 */
@Getter
@AllArgsConstructor
public enum CancelReasonTypeEnum {

    OTHER(0, "其他"),
    NO_NEED(1, "不需要了"),
    WRONG_INFO(2, "信息填写错误"),
    WAIT_TOO_LONG(3, "等待太久"),
    RUNNER_CANNOT_DELIVER(4, "跑腿员无法配送"),
    ABNORMAL(5, "异常情况");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (CancelReasonTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}