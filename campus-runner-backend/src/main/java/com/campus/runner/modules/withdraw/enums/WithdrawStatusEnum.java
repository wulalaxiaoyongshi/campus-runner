package com.campus.runner.modules.withdraw.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 提现状态。
 */
@Getter
@AllArgsConstructor
public enum WithdrawStatusEnum {

    PENDING(0, "待审核"),

    PROCESSING(1, "处理中"),

    SUCCESS(2, "提现成功"),

    REJECTED(3, "审核拒绝"),

    CANCELED(4, "已取消"),

    TRANSFER_FAILED(5, "打款失败");

    private final Integer code;

    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (WithdrawStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}