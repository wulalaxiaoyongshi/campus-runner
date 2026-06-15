package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 平台收入状态枚举。
 */
@Getter
@AllArgsConstructor
public enum PlatformIncomeStatusEnum {

    RECORDED(1, "已入账"),
    REVERSED(2, "已冲正");

    private final Integer code;
    private final String desc;
}