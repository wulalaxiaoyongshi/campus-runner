package com.campus.runner.modules.runner.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 跑腿员申请审核状态。
 */
@Getter
@AllArgsConstructor
public enum RunnerApplicationAuditStatusEnum {

    PENDING(0, "待审核"),
    APPROVED(1, "审核通过"),
    REJECTED(2, "审核拒绝"),
    CANCELED(3, "已撤销");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (RunnerApplicationAuditStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}