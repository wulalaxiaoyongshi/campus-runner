package com.campus.runner.modules.payment.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 支付流水状态枚举。
 */
@Getter
@AllArgsConstructor
public enum PaymentStatusEnum {

    WAIT_PAY(0, "待支付"),
    SUCCESS(1, "支付成功"),
    FAILED(2, "支付失败"),
    CLOSED(3, "支付关闭");

    private final Integer code;
    private final String desc;
}