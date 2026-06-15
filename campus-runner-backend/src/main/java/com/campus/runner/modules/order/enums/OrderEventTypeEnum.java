package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单状态日志事件类型枚举。
 */
@Getter
@AllArgsConstructor
public enum OrderEventTypeEnum {

    CREATE_ORDER(1, "创建订单"),
    PAY_SUCCESS(2, "支付成功"),
    ACCEPT_ORDER(3, "接单"),
    PICKUP(4, "取件"),
    START_DELIVERY(5, "开始配送"),
    DELIVERED(6, "送达"),
    CONFIRM_COMPLETE(7, "确认完成"),
    CANCEL(8, "取消"),
    COMPLAINT(9, "投诉"),
    ADMIN_INTERVENE(10, "管理员介入"),
    CLOSE(11, "关闭");

    private final Integer code;
    private final String desc;
}