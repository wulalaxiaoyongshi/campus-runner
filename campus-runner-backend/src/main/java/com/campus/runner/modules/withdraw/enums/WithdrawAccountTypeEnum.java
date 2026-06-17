package com.campus.runner.modules.withdraw.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 提现收款账户类型。
 */
@Getter
@AllArgsConstructor
public enum WithdrawAccountTypeEnum {

    MANUAL(1, "线下人工"),

    WECHAT(2, "微信零钱"),

    ALIPAY(3, "支付宝"),

    BANK_CARD(4, "银行卡");

    private final Integer code;

    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (WithdrawAccountTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}