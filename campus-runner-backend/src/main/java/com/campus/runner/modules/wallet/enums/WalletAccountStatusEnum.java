package com.campus.runner.modules.wallet.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 钱包账户状态枚举。
 *
 * 对应 wallet_account.account_status：
 * 0 禁用
 * 1 正常
 * 2 冻结
 */
@Getter
@AllArgsConstructor
public enum WalletAccountStatusEnum {

    DISABLED(0, "禁用"),
    NORMAL(1, "正常"),
    FROZEN(2, "冻结");

    private final Integer code;

    private final String desc;
}