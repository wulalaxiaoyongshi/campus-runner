package com.campus.runner.modules.eta.cache;

import com.campus.runner.modules.eta.config.EtaProperties;
import com.campus.runner.modules.eta.entity.EtaConfig;
import com.campus.runner.modules.eta.vo.EtaBacktestJobVO;
import com.campus.runner.modules.eta.vo.EtaEstimateVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * ETA Redis 缓存服务。
 *
 * Redis 在 P07 里的定位：
 * 1. 缓存 ETA 配置，减少频繁查 eta_config。
 * 2. 缓存订单最新 ETA，订单详情页高频读取时减轻 MySQL 压力。
 * 3. 缓存下单前估算 ETA，防止用户短时间重复点击。
 * 4. 做订单 ETA 重算锁，防止位置频繁上报导致重复 MQ 消息。
 * 5. 缓存回测任务进度，后台页面可以快速读取进度。
 */
@Component
@RequiredArgsConstructor
public class EtaCacheService {

    private final RedisTemplate<String, Object> redisTemplate;

    private final ObjectMapper objectMapper;

    private final EtaRedisKeyBuilder keyBuilder;

    private final EtaProperties etaProperties;

    // =========================================================
    // ETA 配置缓存
    // =========================================================

    public EtaConfig getConfig(Long schoolId, Long campusId) {

        Object cached =
                redisTemplate.opsForValue()
                        .get(
                                keyBuilder.configKey(
                                        schoolId,
                                        campusId
                                )
                        );

        return convert(
                cached,
                EtaConfig.class
        );
    }

    public void putConfig(EtaConfig config) {

        if (config == null
                || config.getSchoolId() == null
                || config.getCampusId() == null) {
            return;
        }

        redisTemplate.opsForValue()
                .set(
                        keyBuilder.configKey(
                                config.getSchoolId(),
                                config.getCampusId()
                        ),
                        config,
                        Duration.ofSeconds(
                                etaProperties
                                        .getCache()
                                        .getConfigTtlSeconds()
                        )
                );
    }

    public void evictConfig(
            Long schoolId,
            Long campusId) {

        redisTemplate.delete(
                keyBuilder.configKey(
                        schoolId,
                        campusId
                )
        );
    }

    // =========================================================
    // 订单最新 ETA 缓存
    // =========================================================

    public EtaEstimateVO getLatestEta(
            Long orderId) {

        Object cached =
                redisTemplate.opsForValue()
                        .get(
                                keyBuilder.latestEtaKey(orderId)
                        );

        return convert(
                cached,
                EtaEstimateVO.class
        );
    }

    public void putLatestEta(
            Long orderId,
            EtaEstimateVO eta) {

        if (orderId == null || eta == null) {
            return;
        }

        redisTemplate.opsForValue()
                .set(
                        keyBuilder.latestEtaKey(orderId),
                        eta,
                        Duration.ofSeconds(
                                etaProperties
                                        .getCache()
                                        .getLatestEtaTtlSeconds()
                        )
                );
    }

    public void evictLatestEta(
            Long orderId) {

        redisTemplate.delete(
                keyBuilder.latestEtaKey(orderId)
        );
    }

    // =========================================================
    // 下单前 ETA 估算短缓存
    // =========================================================

    public EtaEstimateVO getPreEstimate(
            Long userId,
            String requestHash) {

        Object cached =
                redisTemplate.opsForValue()
                        .get(
                                keyBuilder.preEstimateKey(
                                        userId,
                                        requestHash
                                )
                        );

        return convert(
                cached,
                EtaEstimateVO.class
        );
    }

    public void putPreEstimate(
            Long userId,
            String requestHash,
            EtaEstimateVO eta) {

        if (userId == null
                || requestHash == null
                || eta == null) {
            return;
        }

        redisTemplate.opsForValue()
                .set(
                        keyBuilder.preEstimateKey(
                                userId,
                                requestHash
                        ),
                        eta,
                        Duration.ofSeconds(
                                etaProperties
                                        .getCache()
                                        .getPreEstimateTtlSeconds()
                        )
                );
    }

    // =========================================================
    // ETA 重算锁
    // =========================================================

    /**
     * 尝试获取订单 ETA 重算锁。
     *
     * 使用场景：
     * 跑腿员位置频繁上报时，不要每次都发 MQ 重算 ETA。
     *
     * 返回 true：
     * 可以发 MQ 重算。
     *
     * 返回 false：
     * 说明短时间内已经触发过重算，本次跳过。
     */
    public boolean tryAcquireRecalculateLock(
            Long orderId,
            Integer intervalSeconds) {

        if (orderId == null) {
            return false;
        }

        int seconds =
                intervalSeconds == null || intervalSeconds <= 0
                        ? 60
                        : intervalSeconds;

        Boolean success =
                redisTemplate.opsForValue()
                        .setIfAbsent(
                                keyBuilder.recalculateLockKey(orderId),
                                "1",
                                Duration.ofSeconds(seconds)
                        );

        return Boolean.TRUE.equals(success);
    }

    public void evictRecalculateLock(
            Long orderId) {

        redisTemplate.delete(
                keyBuilder.recalculateLockKey(orderId)
        );
    }

    // =========================================================
    // 回测任务进度缓存
    // =========================================================

    public EtaBacktestJobVO getBacktestProgress(
            String jobNo) {

        Object cached =
                redisTemplate.opsForValue()
                        .get(
                                keyBuilder.backtestProgressKey(jobNo)
                        );

        return convert(
                cached,
                EtaBacktestJobVO.class
        );
    }

    public void putBacktestProgress(
            EtaBacktestJobVO jobVO) {

        if (jobVO == null
                || jobVO.getJobNo() == null) {
            return;
        }

        redisTemplate.opsForValue()
                .set(
                        keyBuilder.backtestProgressKey(
                                jobVO.getJobNo()
                        ),
                        jobVO,
                        Duration.ofSeconds(
                                etaProperties
                                        .getCache()
                                        .getBacktestProgressTtlSeconds()
                        )
                );
    }

    public void evictBacktestProgress(
            String jobNo) {

        redisTemplate.delete(
                keyBuilder.backtestProgressKey(jobNo)
        );
    }

    // =========================================================
    // 通用转换
    // =========================================================

    private <T> T convert(
            Object cached,
            Class<T> clazz) {

        if (cached == null) {
            return null;
        }

        if (clazz.isInstance(cached)) {
            return clazz.cast(cached);
        }

        return objectMapper.convertValue(
                cached,
                clazz
        );
    }
}