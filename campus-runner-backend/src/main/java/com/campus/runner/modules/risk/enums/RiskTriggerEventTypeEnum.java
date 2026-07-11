package com.campus.runner.modules.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RiskTriggerEventTypeEnum {

    DEVICE_CONTEXT_REPORTED("DEVICE_CONTEXT_REPORTED", "设备上下文上报"),
    ORDER_CREATED("ORDER_CREATED", "订单创建"),
    ORDER_PAID("ORDER_PAID", "订单支付"),
    ORDER_CANCELLED("ORDER_CANCELLED", "订单取消"),
    ORDER_COMPLETED("ORDER_COMPLETED", "订单完成"),
    REFUND_CREATED("REFUND_CREATED", "退款创建"),
    COMPLAINT_CREATED("COMPLAINT_CREATED", "投诉创建");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        for (RiskTriggerEventTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(String code) {
        for (RiskTriggerEventTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}