package com.campus.runner.common.auth;

/**
 * 角色编码常量。
 *
 * 注意：
 * 1. 管理端角色编码需要和 admin_role.role_code 保持一致。
 * 2. 小程序端角色编码由后端根据用户状态计算。
 */
public final class RoleCodeConstant {

    private RoleCodeConstant() {
    }

    /**
     * 超级管理员。
     *
     * 对应 admin_user.super_admin_flag = 1。
     */
    public static final String SUPER_ADMIN = "SUPER_ADMIN";

    /**
     * 普通管理员。
     *
     * 对应 admin_role.role_code = NORMAL_ADMIN。
     */
    public static final String NORMAL_ADMIN = "NORMAL_ADMIN";

    /**
     * 财务管理员。
     *
     * 对应 admin_role.role_code = FINANCE_ADMIN。
     */
    public static final String FINANCE_ADMIN = "FINANCE_ADMIN";

    /**
     * 小程序普通用户。
     */
    public static final String APP_USER = "APP_USER";

    /**
     * 小程序跑腿员。
     *
     * sys_user.runner_status = 2 时拥有该角色。
     */
    public static final String RUNNER = "RUNNER";
}