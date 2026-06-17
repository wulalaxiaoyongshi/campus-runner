package com.campus.runner.modules.message.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 站内消息关联业务类型。
 */
@Getter
@AllArgsConstructor
public enum NotifyBizTypeEnum {

    /**
     * 不关联具体业务。
     */
    NONE(0, "无"),

    /**
     * 关联校园跑腿订单。
     */
    ORDER(1, "订单"),

    /**
     * 关联跑腿员申请。
     */
    RUNNER_APPLICATION(2, "跑腿员申请"),

    /**
     * 关联提现记录。
     */
    WITHDRAW(3, "提现"),

    /**
     * 关联订单投诉。
     */
    COMPLAINT(4, "投诉");

    private final Integer code;

    private final String desc;

    public static boolean isValid(Integer code) {

        if (code == null) {
            return false;
        }

        for (NotifyBizTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}