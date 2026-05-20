package com.campus.runner.common.auth;

import cn.dev33.satoken.stp.StpLogic;

/**
 * Sa-Token 多账号体系工具类。
 *
 * 为什么要有这个类：
 * 1. 小程序用户端和管理后台端不能共用登录体系。
 * 2. app token 不能访问 admin 接口。
 * 3. admin token 不能访问 app 接口。
 *
 * 使用规范：
 * 1. 小程序端登录、校验、退出统一使用 StpKit.APP。
 * 2. 管理端登录、校验、退出统一使用 StpKit.ADMIN。
 * 3. 不要在业务代码里混用 StpUtil。
 */
public final class StpKit {

    private StpKit() {
    }

    /**
     * 小程序用户端登录体系。
     */
    public static final StpLogic APP = new StpLogic("app");

    /**
     * 管理后台端登录体系。
     */
    public static final StpLogic ADMIN = new StpLogic("admin");
}