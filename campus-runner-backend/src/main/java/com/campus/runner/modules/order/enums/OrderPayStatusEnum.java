package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单支付状态枚举。
 */
@Getter
@AllArgsConstructor
public enum OrderPayStatusEnum {

    UNPAID(0, "未支付"),
    PAID(1, "已支付"),
    REFUNDED(2, "已退款"),
    PAY_CLOSED(3, "支付关闭");

    private final Integer code;
    private final String desc;
}