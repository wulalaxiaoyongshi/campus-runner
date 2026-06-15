package com.campus.runner.modules.payment.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 退款状态枚举。
 */
@Getter
@AllArgsConstructor
public enum RefundStatusEnum {

    PROCESSING(0, "处理中"),
    SUCCESS(1, "退款成功"),
    FAILED(2, "退款失败");

    private final Integer code;
    private final String desc;
}