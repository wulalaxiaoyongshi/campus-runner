package com.campus.runner.modules.auth.security.impl;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.config.AdminLoginSecurityProperties;
import com.campus.runner.modules.auth.security.AdminLoginSecurityService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * 管理端登录安全服务实现。
 *
 * Redis Key：
 * admin:login:account:fail:{username}
 * admin:login:account:lock:{username}
 * admin:login:ip:fail:{ip}
 * admin:login:ip:lock:{ip}
 */
@Service
@RequiredArgsConstructor
public class AdminLoginSecurityServiceImpl implements AdminLoginSecurityService {

    private static final String ACCOUNT_FAIL_KEY_PREFIX = "admin:login:account:fail:";
    private static final String ACCOUNT_LOCK_KEY_PREFIX = "admin:login:account:lock:";
    private static final String IP_FAIL_KEY_PREFIX = "admin:login:ip:fail:";
    private static final String IP_LOCK_KEY_PREFIX = "admin:login:ip:lock:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final AdminLoginSecurityProperties properties;

    @Override
    public void checkBeforeLogin(String username, String ip) {
        String safeUsername = normalizeUsername(username);
        String safeIp = normalizeIp(ip);

        String ipLockKey = ipLockKey(safeIp);
        if (Boolean.TRUE.equals(redisTemplate.hasKey(ipLockKey))) {
            Long remainSeconds = redisTemplate.getExpire(ipLockKey);
            throw new BusinessException(
                    ErrorCodeEnum.LOGIN_TOO_FREQUENT,
                    "登录请求过于频繁，请 " + formatRemainSeconds(remainSeconds) + " 后再试"
            );
        }

        String accountLockKey = accountLockKey(safeUsername);
        if (Boolean.TRUE.equals(redisTemplate.hasKey(accountLockKey))) {
            Long remainSeconds = redisTemplate.getExpire(accountLockKey);
            throw new BusinessException(
                    ErrorCodeEnum.ACCOUNT_TEMP_LOCKED,
                    "账号已临时锁定，请 " + formatRemainSeconds(remainSeconds) + " 后再试"
            );
        }
    }

    @Override
    public void recordLoginFail(String username, String ip) {
        String safeUsername = normalizeUsername(username);
        String safeIp = normalizeIp(ip);

        increaseAccountFailCount(safeUsername);
        increaseIpFailCount(safeIp);
    }

    @Override
    public void recordLoginSuccess(String username, String ip) {
        String safeUsername = normalizeUsername(username);
        String safeIp = normalizeIp(ip);

        redisTemplate.delete(accountFailKey(safeUsername));
        redisTemplate.delete(accountLockKey(safeUsername));
        redisTemplate.delete(ipFailKey(safeIp));
    }

    @Override
    public boolean isCaptchaRequired(String username, String ip) {
        if (!Boolean.TRUE.equals(properties.getCaptchaEnabled())) {
            return false;
        }

        String safeUsername = normalizeUsername(username);
        String safeIp = normalizeIp(ip);

        return Boolean.TRUE.equals(redisTemplate.hasKey(accountFailKey(safeUsername)))
                || Boolean.TRUE.equals(redisTemplate.hasKey(ipFailKey(safeIp)));
    }

    @Override
    public Long getAccountLockRemainSeconds(String username) {
        String safeUsername = normalizeUsername(username);
        Long expire = redisTemplate.getExpire(accountLockKey(safeUsername));
        return expire == null || expire < 0 ? 0L : expire;
    }

    private void increaseAccountFailCount(String username) {
        String failKey = accountFailKey(username);
        Long failCount = redisTemplate.opsForValue().increment(failKey);

        if (failCount != null && failCount == 1L) {
            redisTemplate.expire(failKey, Duration.ofSeconds(properties.getFailWindowSeconds()));
        }

        if (failCount != null && failCount >= properties.getMaxAccountFailCount()) {
            redisTemplate.opsForValue().set(
                    accountLockKey(username),
                    "1",
                    Duration.ofSeconds(properties.getAccountLockSeconds())
            );
        }
    }

    private void increaseIpFailCount(String ip) {
        String failKey = ipFailKey(ip);
        Long failCount = redisTemplate.opsForValue().increment(failKey);

        if (failCount != null && failCount == 1L) {
            redisTemplate.expire(failKey, Duration.ofSeconds(properties.getFailWindowSeconds()));
        }

        if (failCount != null && failCount >= properties.getMaxIpFailCount()) {
            redisTemplate.opsForValue().set(
                    ipLockKey(ip),
                    "1",
                    Duration.ofSeconds(properties.getIpLockSeconds())
            );
        }
    }

    private String accountFailKey(String username) {
        return ACCOUNT_FAIL_KEY_PREFIX + username;
    }

    private String accountLockKey(String username) {
        return ACCOUNT_LOCK_KEY_PREFIX + username;
    }

    private String ipFailKey(String ip) {
        return IP_FAIL_KEY_PREFIX + ip;
    }

    private String ipLockKey(String ip) {
        return IP_LOCK_KEY_PREFIX + ip;
    }

    private String normalizeUsername(String username) {
        return StringUtils.hasText(username) ? username.trim().toLowerCase() : "unknown";
    }

    private String normalizeIp(String ip) {
        return StringUtils.hasText(ip) ? ip.trim() : "unknown";
    }

    private String formatRemainSeconds(Long remainSeconds) {
        if (remainSeconds == null || remainSeconds <= 0) {
            return "稍后";
        }
        if (remainSeconds < 60) {
            return remainSeconds + "秒";
        }

        long minutes = remainSeconds / 60;
        long seconds = remainSeconds % 60;
        return seconds == 0 ? minutes + "分钟" : minutes + "分钟" + seconds + "秒";
    }
}
