package com.campus.runner.modules.payment.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 退款渠道枚举。
 */
@Getter
@AllArgsConstructor
public enum RefundChannelEnum {

    MOCK(1, "模拟退款"),
    WECHAT(2, "微信退款");

    private final Integer code;
    private final String desc;
}