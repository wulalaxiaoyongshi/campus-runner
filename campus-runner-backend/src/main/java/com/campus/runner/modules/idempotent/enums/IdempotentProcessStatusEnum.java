package com.campus.runner.modules.idempotent.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 幂等处理状态枚举。
 */
@Getter
@AllArgsConstructor
public enum IdempotentProcessStatusEnum {

    PROCESSING(0, "处理中"),
    SUCCESS(1, "处理成功"),
    FAILED(2, "处理失败");

    private final Integer code;
    private final String desc;
}