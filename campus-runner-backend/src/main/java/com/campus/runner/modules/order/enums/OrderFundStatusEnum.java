package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单资金状态枚举。
 */
@Getter
@AllArgsConstructor
public enum OrderFundStatusEnum {

    UNFROZEN(0, "未冻结"),
    FROZEN(1, "已冻结"),
    SETTLED(2, "已结算"),
    REFUNDED(3, "已退款"),
    CLOSED(4, "已关闭");

    private final Integer code;
    private final String desc;
}