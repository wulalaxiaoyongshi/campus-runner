package com.campus.runner.common.constants;

/**
 * Redis Key 常量。
 *
 * 作用：
 * 1. 统一管理 Redis Key 前缀。
 * 2. 避免业务代码中散落魔法字符串。
 * 3. 方便后续统一清理、监控和迁移。
 */
public final class RedisKeyConstant {

    private RedisKeyConstant() {
    }

    /** 管理员账号登录失败次数。 */
    public static final String ADMIN_LOGIN_ACCOUNT_FAIL_PREFIX = "campus:runner:admin:login:account:fail:";

    /** 管理员账号锁定标记。 */
    public static final String ADMIN_LOGIN_ACCOUNT_LOCK_PREFIX = "campus:runner:admin:login:account:lock:";

    /** 管理端登录 IP 请求计数。 */
    public static final String ADMIN_LOGIN_IP_ATTEMPT_PREFIX = "campus:runner:admin:login:ip:attempt:";

    /** 管理端登录 IP 锁定标记。 */
    public static final String ADMIN_LOGIN_IP_LOCK_PREFIX = "campus:runner:admin:login:ip:lock:";
}
