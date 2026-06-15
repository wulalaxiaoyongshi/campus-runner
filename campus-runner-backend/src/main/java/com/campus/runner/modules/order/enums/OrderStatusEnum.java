package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单状态枚举。
 */
@Getter
@AllArgsConstructor
public enum OrderStatusEnum {

    WAIT_PAY(0, "待支付"),
    WAIT_ACCEPT(1, "待接单"),
    ACCEPTED(2, "已接单"),
    PICKED_UP(3, "已取件"),
    DELIVERING(4, "配送中"),
    WAIT_CONFIRM(5, "待确认"),
    COMPLETED(6, "已完成"),
    CANCELED(7, "已取消"),
    COMPLAINT_PROCESSING(8, "投诉处理中"),
    PLATFORM_PROCESSING(9, "平台处理中"),
    CLOSED(10, "已关闭");

    private final Integer code;
    private final String desc;

    public static boolean isTerminal(Integer status) {
        return COMPLETED.code.equals(status)
                || CANCELED.code.equals(status)
                || CLOSED.code.equals(status);
    }

    public static boolean isValid(Integer status) {
        if (status == null) {
            return false;
        }

        for (OrderStatusEnum item : values()) {
            if (item.code.equals(status)) {
                return true;
            }
        }

        return false;
    }
}