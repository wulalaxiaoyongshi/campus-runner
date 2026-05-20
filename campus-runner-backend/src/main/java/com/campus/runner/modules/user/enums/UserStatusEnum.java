package com.campus.runner.modules.user.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 小程序用户状态枚举。
 */
@Getter
@AllArgsConstructor
public enum UserStatusEnum {

    DISABLED(0, "禁用"),
    ENABLED(1, "正常");

    private final Integer code;
    private final String desc;
}