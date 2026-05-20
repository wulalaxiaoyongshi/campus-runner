package com.campus.runner.modules.user.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 跑腿员状态枚举。
 */
@Getter
@AllArgsConstructor
public enum RunnerStatusEnum {

    NOT_APPLIED(0, "未申请"),
    AUDITING(1, "审核中"),
    CERTIFIED(2, "已认证"),
    REJECTED(3, "已驳回"),
    FROZEN(4, "已冻结");

    private final Integer code;
    private final String desc;
}