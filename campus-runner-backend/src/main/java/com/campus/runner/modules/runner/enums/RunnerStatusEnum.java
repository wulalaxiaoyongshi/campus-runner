package com.campus.runner.modules.runner.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 小程序用户跑腿员状态。
 *
 * 对应 sys_user.runner_status。
 */
@Getter
@AllArgsConstructor
public enum RunnerStatusEnum {

    NOT_APPLIED(0, "未申请"),
    AUDITING(1, "审核中"),
    CERTIFIED(2, "已认证"),
    REJECTED(3, "已拒绝"),
    FROZEN(4, "已冻结");

    private final Integer code;
    private final String desc;

    public static boolean isRunnerManageStatus(Integer code) {
        return CERTIFIED.code.equals(code) || FROZEN.code.equals(code);
    }
}