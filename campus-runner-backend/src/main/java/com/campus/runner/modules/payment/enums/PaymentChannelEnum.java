package com.campus.runner.modules.payment.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 支付渠道枚举。
 */
@Getter
@AllArgsConstructor
public enum PaymentChannelEnum {

    MOCK(1, "模拟支付"),
    WECHAT(2, "微信支付");

    private final Integer code;
    private final String desc;
}