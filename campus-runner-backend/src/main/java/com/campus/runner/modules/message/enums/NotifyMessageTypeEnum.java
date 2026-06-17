package com.campus.runner.modules.message.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 站内消息类型。
 */
@Getter
@AllArgsConstructor
public enum NotifyMessageTypeEnum {

    /**
     * 订单状态变化、接单、送达、完成等消息。
     */
    ORDER(1, "订单消息"),

    /**
     * 跑腿员申请审核等消息。
     */
    AUDIT(2, "审核消息"),

    /**
     * 提现申请、审核、成功、失败等消息。
     */
    WITHDRAW(3, "提现消息"),

    /**
     * 投诉提交、处理、退款、驳回等消息。
     */
    COMPLAINT(4, "投诉消息"),

    /**
     * 系统级消息。
     */
    SYSTEM(5, "系统消息");

    private final Integer code;

    private final String desc;

    public static boolean isValid(Integer code) {

        if (code == null) {
            return false;
        }

        for (NotifyMessageTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}