package com.campus.runner.modules.wallet.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 钱包流水状态枚举。
 */
@Getter
@AllArgsConstructor
public enum WalletFlowStatusEnum {

    FAILED(0, "失败"),
    SUCCESS(1, "成功");

    private final Integer code;
    private final String desc;
}