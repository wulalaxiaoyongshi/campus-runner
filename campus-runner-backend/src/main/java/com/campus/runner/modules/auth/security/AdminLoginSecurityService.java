package com.campus.runner.modules.auth.security;

/**
 * 管理端登录安全服务。
 *
 * 业务含义：
 * 1. 登录前检查账号是否被锁。
 * 2. 登录前检查 IP 是否请求过于频繁。
 * 3. 登录失败后累计失败次数。
 * 4. 登录成功后清理失败计数。
 */
public interface AdminLoginSecurityService {

    void checkBeforeLogin(String username, String ip);

    void recordLoginFail(String username, String ip);

    void recordLoginSuccess(String username, String ip);

    boolean isCaptchaRequired(String username, String ip);

    Long getAccountLockRemainSeconds(String username);
}
