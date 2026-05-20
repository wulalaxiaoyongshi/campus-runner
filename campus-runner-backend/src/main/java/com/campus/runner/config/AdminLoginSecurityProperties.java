package com.campus.runner.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 管理端登录安全配置。
 *
 * 配置来源：application.yml 或 application-dev.yml。
 * 配置前缀：campus-runner.security.admin-login
 */

@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.security.admin-login")
public class AdminLoginSecurityProperties {

    /** 同一个账号最大连续失败次数。 */
    private Integer maxAccountFailCount;
    /** 账号临时锁定时间，单位秒。 */
    private Long accountLockSeconds;

    /** 同一个 IP 在统计窗口内最大失败次数。 */
    private Integer maxIpFailCount;

    /** IP 临时限制时间，单位秒。 */
    private Long ipLockSeconds;

    /** 失败次数统计窗口，单位秒。 */
    private Long failWindowSeconds;

    /** 是否启用验证码。 */
    private Boolean captchaEnabled;
}

