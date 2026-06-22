package com.campus.runner.modules.monitor.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 业务告警类型枚举。
 *
 * P01 先定义统一告警类型。
 * P02 订单超时、P09 风控、P13 AI 客服等模块后续都可以写入 business_alert。
 */
@Getter
@AllArgsConstructor
public enum AlertTypeEnum {

    ORDER_TIMEOUT(1, "订单超时"),
    PAYMENT_EXCEPTION(2, "支付异常"),
    REFUND_EXCEPTION(3, "退款异常"),
    WITHDRAW_EXCEPTION(4, "提现异常"),
    COMPLAINT_BACKLOG(5, "投诉积压"),
    IDEMPOTENT_EXCEPTION(6, "幂等异常"),
    SYSTEM_EXCEPTION(7, "系统异常"),
    AI_EXCEPTION(8, "AI异常"),
    RISK_EXCEPTION(9, "风控异常");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (AlertTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }

    public static String getDesc(Integer code) {
        if (code == null) {
            return "";
        }

        for (AlertTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}