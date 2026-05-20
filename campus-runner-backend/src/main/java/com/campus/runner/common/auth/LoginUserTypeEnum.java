package com.campus.runner.common.auth;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 登录用户类型。
 */
@Getter
@AllArgsConstructor
public enum LoginUserTypeEnum {

    APP_USER(1, "小程序用户"),
    ADMIN_USER(2, "后台管理员");

    private final Integer code;
    private final String desc;
}