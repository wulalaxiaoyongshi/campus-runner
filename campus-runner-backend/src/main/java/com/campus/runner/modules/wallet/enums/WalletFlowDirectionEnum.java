package com.campus.runner.modules.wallet.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 钱包资金方向枚举。
 */
@Getter
@AllArgsConstructor
public enum WalletFlowDirectionEnum {

    INCOME(1, "收入"),
    EXPENSE(2, "支出"),
    FREEZE(3, "冻结"),
    UNFREEZE(4, "解冻");

    private final Integer code;
    private final String desc;
}