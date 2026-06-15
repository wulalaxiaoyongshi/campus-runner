package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单操作人类型枚举。
 */
@Getter
@AllArgsConstructor
public enum OrderOperatorTypeEnum {

    USER(1, "用户"),
    RUNNER(2, "跑腿员"),
    ADMIN(3, "管理员"),
    SYSTEM(4, "系统");

    private final Integer code;
    private final String desc;
}