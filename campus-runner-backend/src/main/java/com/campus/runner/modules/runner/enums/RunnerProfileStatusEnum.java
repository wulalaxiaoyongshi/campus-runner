package com.campus.runner.modules.runner.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 跑腿员档案状态枚举。
 */
@Getter
@AllArgsConstructor
public enum RunnerProfileStatusEnum {

    DISABLED(0, "禁用"),
    NORMAL(1, "正常"),
    FROZEN(2, "冻结"),
    BLACKLISTED(3, "拉黑");

    private final Integer code;
    private final String desc;
}