package com.campus.runner.modules.wallet.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 钱包流水类型枚举。
 */
@Getter
@AllArgsConstructor
public enum WalletFlowTypeEnum {

    ORDER_INCOME(1, "订单收入"),
    WITHDRAW_FREEZE(2, "提现冻结"),
    WITHDRAW_SUCCESS(3, "提现成功"),
    WITHDRAW_REJECT_RETURN(4, "提现拒绝退回"),
    REFUND(5, "退款"),
    MANUAL_ADJUST(6, "人工调整"),
    PLATFORM_PENALTY(7, "平台处罚");

    private final Integer code;
    private final String desc;
}