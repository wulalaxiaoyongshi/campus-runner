package com.campus.runner.modules.risk.cache;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.risk.config.RiskProperties;
import com.campus.runner.modules.risk.entity.RiskBlacklist;
import com.campus.runner.modules.risk.entity.RiskDeviceContext;
import com.campus.runner.modules.risk.entity.RiskRule;
import com.campus.runner.modules.risk.vo.RiskStatisticsVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/**
 * P09 风控 Redis 缓存服务。
 *
 * 当前统一使用 StringRedisTemplate + JSON 字符串。
 *
 * 好处：
 * 1. 避免 RedisTemplate<Object> 序列化类型不一致问题。
 * 2. Redis 中看到的是可读 JSON。
 * 3. 后续排查缓存问题更方便。
 */
@Service
@RequiredArgsConstructor
public class RiskCacheService {

    private static final String LOCK_VALUE = "1";

    private final StringRedisTemplate stringRedisTemplate;

    private final ObjectMapper objectMapper;

    private final RiskRedisKeyBuilder keyBuilder;

    private final RiskProperties riskProperties;

    // =========================================================
    // 风控规则缓存
    // =========================================================

    /**
     * 获取全部启用风控规则缓存。
     */
    public List<RiskRule> getActiveRules(
            Long schoolId,
            Long campusId) {

        String key =
                keyBuilder.activeRulesKey(
                        schoolId,
                        campusId
                );

        String json =
                stringRedisTemplate
                        .opsForValue()
                        .get(key);

        return readList(
                json,
                new TypeReference<List<RiskRule>>() {
                }
        );
    }

    /**
     * 写入全部启用风控规则缓存。
     */
    public void putActiveRules(
            Long schoolId,
            Long campusId,
            List<RiskRule> rules) {

        String key =
                keyBuilder.activeRulesKey(
                        schoolId,
                        campusId
                );

        setJson(
                key,
                rules,
                ttlSeconds(
                        riskProperties
                                .getCache()
                                .getActiveRulesTtlSeconds()
                )
        );
    }

    /**
     * 删除全部启用规则缓存。
     */
    public void evictActiveRules(
            Long schoolId,
            Long campusId) {

        String key =
                keyBuilder.activeRulesKey(
                        schoolId,
                        campusId
                );

        stringRedisTemplate.delete(key);
    }

    /**
     * 获取某个触发事件类型下的启用规则缓存。
     */
    public List<RiskRule> getActiveRulesByTriggerEventType(
            Long schoolId,
            Long campusId,
            String triggerEventType) {

        if (!StringUtils.hasText(triggerEventType)) {
            return null;
        }

        String key =
                keyBuilder.activeRulesByTriggerKey(
                        schoolId,
                        campusId,
                        triggerEventType
                );

        String json =
                stringRedisTemplate
                        .opsForValue()
                        .get(key);

        return readList(
                json,
                new TypeReference<List<RiskRule>>() {
                }
        );
    }

    /**
     * 写入某个触发事件类型下的启用规则缓存。
     */
    public void putActiveRulesByTriggerEventType(
            Long schoolId,
            Long campusId,
            String triggerEventType,
            List<RiskRule> rules) {

        if (!StringUtils.hasText(triggerEventType)) {
            return;
        }

        String key =
                keyBuilder.activeRulesByTriggerKey(
                        schoolId,
                        campusId,
                        triggerEventType
                );

        setJson(
                key,
                rules,
                ttlSeconds(
                        riskProperties
                                .getCache()
                                .getActiveRulesTtlSeconds()
                )
        );
    }

    /**
     * 删除某个触发事件类型的规则缓存。
     */
    public void evictActiveRulesByTriggerEventType(
            Long schoolId,
            Long campusId,
            String triggerEventType) {

        if (!StringUtils.hasText(triggerEventType)) {
            return;
        }

        String key =
                keyBuilder.activeRulesByTriggerKey(
                        schoolId,
                        campusId,
                        triggerEventType
                );

        stringRedisTemplate.delete(key);
    }

    // =========================================================
    // 风险名单缓存
    // =========================================================

    /**
     * 查询生效风险名单缓存。
     */
    public RiskBlacklist getActiveBlacklist(
            String activeKey) {

        if (!StringUtils.hasText(activeKey)) {
            return null;
        }

        String key =
                keyBuilder.activeBlacklistKey(
                        activeKey
                );

        String json =
                stringRedisTemplate
                        .opsForValue()
                        .get(key);

        return readObject(
                json,
                RiskBlacklist.class
        );
    }

    /**
     * 写入生效风险名单缓存。
     */
    public void putActiveBlacklist(
            String activeKey,
            RiskBlacklist blacklist) {

        if (!StringUtils.hasText(activeKey)
                || blacklist == null) {
            return;
        }

        String key =
                keyBuilder.activeBlacklistKey(
                        activeKey
                );

        setJson(
                key,
                blacklist,
                ttlSeconds(
                        riskProperties
                                .getCache()
                                .getBlacklistTtlSeconds()
                )
        );
    }

    /**
     * 删除生效风险名单缓存。
     */
    public void evictActiveBlacklist(
            String activeKey) {

        if (!StringUtils.hasText(activeKey)) {
            return;
        }

        String key =
                keyBuilder.activeBlacklistKey(
                        activeKey
                );

        stringRedisTemplate.delete(key);
    }

    /**
     * 判断某主体是否命中缓存中的风险名单。
     *
     * 注意：
     * 这里只查缓存，不回查数据库。
     * 后续业务 Service 会采用：
     * 先查 Redis，未命中再查 MySQL，再回填 Redis。
     */
    public boolean hasActiveBlacklistCache(
            String activeKey) {

        return getActiveBlacklist(activeKey) != null;
    }

    // =========================================================
    // 设备上下文缓存
    // =========================================================

    /**
     * 获取用户最新设备上下文缓存。
     */
    public RiskDeviceContext getLatestDeviceContextByUser(
            Long userId) {

        if (userId == null) {
            return null;
        }

        String key =
                keyBuilder.latestDeviceContextByUserKey(
                        userId
                );

        String json =
                stringRedisTemplate
                        .opsForValue()
                        .get(key);

        return readObject(
                json,
                RiskDeviceContext.class
        );
    }

    /**
     * 缓存用户最新设备上下文。
     */
    public void putLatestDeviceContextByUser(
            Long userId,
            RiskDeviceContext context) {

        if (userId == null || context == null) {
            return;
        }

        String key =
                keyBuilder.latestDeviceContextByUserKey(
                        userId
                );

        setJson(
                key,
                context,
                ttlSeconds(
                        riskProperties
                                .getCache()
                                .getDeviceContextTtlSeconds()
                )
        );
    }

    /**
     * 获取设备指纹最新上下文缓存。
     */
    public RiskDeviceContext getLatestDeviceContextByFingerprint(
            String deviceFingerprint) {

        if (!StringUtils.hasText(deviceFingerprint)) {
            return null;
        }

        String key =
                keyBuilder.latestDeviceContextByFingerprintKey(
                        deviceFingerprint
                );

        String json =
                stringRedisTemplate
                        .opsForValue()
                        .get(key);

        return readObject(
                json,
                RiskDeviceContext.class
        );
    }

    /**
     * 缓存设备指纹最新上下文。
     */
    public void putLatestDeviceContextByFingerprint(
            String deviceFingerprint,
            RiskDeviceContext context) {

        if (!StringUtils.hasText(deviceFingerprint)
                || context == null) {
            return;
        }

        String key =
                keyBuilder.latestDeviceContextByFingerprintKey(
                        deviceFingerprint
                );

        setJson(
                key,
                context,
                ttlSeconds(
                        riskProperties
                                .getCache()
                                .getDeviceContextTtlSeconds()
                )
        );
    }

    /**
     * 删除用户设备上下文缓存。
     */
    public void evictLatestDeviceContextByUser(
            Long userId) {

        if (userId == null) {
            return;
        }

        stringRedisTemplate.delete(
                keyBuilder.latestDeviceContextByUserKey(
                        userId
                )
        );
    }

    /**
     * 删除设备指纹上下文缓存。
     */
    public void evictLatestDeviceContextByFingerprint(
            String deviceFingerprint) {

        if (!StringUtils.hasText(deviceFingerprint)) {
            return;
        }

        stringRedisTemplate.delete(
                keyBuilder.latestDeviceContextByFingerprintKey(
                        deviceFingerprint
                )
        );
    }

    // =========================================================
    // 限频锁
    // =========================================================

    /**
     * 设备上下文上报限频。
     *
     * 返回 true：拿到锁，可以上报。
     * 返回 false：太频繁。
     */
    public boolean tryAcquireDeviceContextReportLock(
            Long userId,
            String deviceFingerprint) {

        if (userId == null
                || !StringUtils.hasText(deviceFingerprint)) {
            return false;
        }

        String key =
                keyBuilder.deviceContextReportLockKey(
                        userId,
                        deviceFingerprint
                );

        Boolean success =
                stringRedisTemplate
                        .opsForValue()
                        .setIfAbsent(
                                key,
                                LOCK_VALUE,
                                Duration.ofSeconds(
                                        ttlSeconds(
                                                riskProperties
                                                        .getCache()
                                                        .getDeviceContextReportLockTtlSeconds()
                                        )
                                )
                        );

        return Boolean.TRUE.equals(success);
    }

    /**
     * 释放设备上下文上报限频锁。
     *
     * 一般不主动释放，让它自然过期即可。
     * 如果业务失败并希望用户立即重试，可调用此方法。
     */
    public void evictDeviceContextReportLock(
            Long userId,
            String deviceFingerprint) {

        if (userId == null
                || !StringUtils.hasText(deviceFingerprint)) {
            return;
        }

        stringRedisTemplate.delete(
                keyBuilder.deviceContextReportLockKey(
                        userId,
                        deviceFingerprint
                )
        );
    }

    /**
     * 申诉防重复提交锁。
     */
    public boolean tryAcquireAppealLock(
            Long userId,
            String targetKey) {

        if (userId == null
                || !StringUtils.hasText(targetKey)) {
            return false;
        }

        String key =
                keyBuilder.appealLockKey(
                        userId,
                        targetKey
                );

        Boolean success =
                stringRedisTemplate
                        .opsForValue()
                        .setIfAbsent(
                                key,
                                LOCK_VALUE,
                                Duration.ofSeconds(
                                        ttlSeconds(
                                                riskProperties
                                                        .getCache()
                                                        .getAppealLockTtlSeconds()
                                        )
                                )
                        );

        return Boolean.TRUE.equals(success);
    }

    public void evictAppealLock(
            Long userId,
            String targetKey) {

        if (userId == null
                || !StringUtils.hasText(targetKey)) {
            return;
        }

        stringRedisTemplate.delete(
                keyBuilder.appealLockKey(
                        userId,
                        targetKey
                )
        );
    }

    // =========================================================
    // 统计缓存
    // =========================================================

    public RiskStatisticsVO getStatistics(
            Long schoolId,
            Long campusId,
            String queryHash) {

        if (!StringUtils.hasText(queryHash)) {
            return null;
        }

        String key =
                keyBuilder.statisticsKey(
                        schoolId,
                        campusId,
                        queryHash
                );

        String json =
                stringRedisTemplate
                        .opsForValue()
                        .get(key);

        return readObject(
                json,
                RiskStatisticsVO.class
        );
    }

    public void putStatistics(
            Long schoolId,
            Long campusId,
            String queryHash,
            RiskStatisticsVO statisticsVO) {

        if (!StringUtils.hasText(queryHash)
                || statisticsVO == null) {
            return;
        }

        String key =
                keyBuilder.statisticsKey(
                        schoolId,
                        campusId,
                        queryHash
                );

        setJson(
                key,
                statisticsVO,
                ttlSeconds(
                        riskProperties
                                .getCache()
                                .getStatisticsTtlSeconds()
                )
        );
    }

    public void evictStatistics(
            Long schoolId,
            Long campusId,
            String queryHash) {

        if (!StringUtils.hasText(queryHash)) {
            return;
        }

        String key =
                keyBuilder.statisticsKey(
                        schoolId,
                        campusId,
                        queryHash
                );

        stringRedisTemplate.delete(key);
    }

    // =========================================================
    // 规则命中计数
    // =========================================================

    /**
     * 增加规则命中次数。
     */
    public Long incrementRuleHitCount(
            Long ruleId) {

        if (ruleId == null) {
            return 0L;
        }

        String key =
                keyBuilder.ruleHitCountKey(
                        ruleId,
                        LocalDate.now()
                );

        Long count =
                stringRedisTemplate
                        .opsForValue()
                        .increment(key);

        /*
         * 命中计数保留 7 天。
         */
        stringRedisTemplate.expire(
                key,
                Duration.ofDays(7)
        );

        return count == null ? 0L : count;
    }

    /**
     * 查询规则命中次数。
     */
    public Long getRuleHitCount(
            Long ruleId,
            LocalDate date) {

        if (ruleId == null) {
            return 0L;
        }

        String key =
                keyBuilder.ruleHitCountKey(
                        ruleId,
                        date
                );

        String value =
                stringRedisTemplate
                        .opsForValue()
                        .get(key);

        if (!StringUtils.hasText(value)) {
            return 0L;
        }

        try {
            return Long.valueOf(value);
        } catch (NumberFormatException exception) {
            return 0L;
        }
    }

    // =========================================================
    // JSON 工具方法
    // =========================================================

    private void setJson(
            String key,
            Object value,
            long ttlSeconds) {

        if (!StringUtils.hasText(key)
                || value == null) {
            return;
        }

        try {
            String json =
                    objectMapper.writeValueAsString(
                            value
                    );

            stringRedisTemplate
                    .opsForValue()
                    .set(
                            key,
                            json,
                            Duration.ofSeconds(
                                    ttlSeconds
                            )
                    );

        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "风控缓存序列化失败"
            );
        }
    }

    private <T> T readObject(
            String json,
            Class<T> clazz) {

        if (!StringUtils.hasText(json)) {
            return null;
        }

        try {
            return objectMapper.readValue(
                    json,
                    clazz
            );
        } catch (JsonProcessingException exception) {
            return null;
        }
    }

    private <T> T readList(
            String json,
            TypeReference<T> typeReference) {

        if (!StringUtils.hasText(json)) {
            return null;
        }

        try {
            return objectMapper.readValue(
                    json,
                    typeReference
            );
        } catch (JsonProcessingException exception) {
            return null;
        }
    }

    private long ttlSeconds(
            Long value) {

        if (value == null || value <= 0) {
            return 60L;
        }

        return value;
    }
}