package com.campus.runner.modules.dispatch.cache;

import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.campus.runner.modules.dispatch.config.DispatchProperties;
import com.campus.runner.modules.dispatch.entity.DispatchConfig;
import com.campus.runner.modules.dispatch.vo.DispatchCandidateListVO;
import com.campus.runner.modules.dispatch.vo.DispatchTaskVO;
import com.campus.runner.modules.dispatch.vo.RunnerOrderRecommendationListVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Set;

/**
 * 智能派单 Redis 缓存服务。
 *
 * 缓存内容：
 * 1. 派单配置
 * 2. 订单候选跑腿员
 * 3. 跑腿员推荐订单
 * 4. 订单派单锁
 * 5. 推荐反馈锁
 * 6. 派单任务进度
 */
@Service
@RequiredArgsConstructor
public class DispatchCacheService {

    private final RedisTemplate<String, Object> redisTemplate;

    private final ObjectMapper objectMapper;

    private final DispatchRedisKeyBuilder keyBuilder;

    private final DispatchProperties dispatchProperties;

    // AppDispatchServiceImpl normalizes the only list cache writer to limits 1..50.
    // Bound multi-key DEL commands and avoid a key-space search per recommendation.
    public void evictRecommendationPages(Set<Long> runners) {
        var keys = new java.util.ArrayList<String>(1000);
        for (Long id : runners) {
            for (int limit = 1; limit <= 50; limit++) {
                keys.add(keyBuilder.recommendationKey(id, limit));
            }
            if (keys.size() == 1000) {
                redisTemplate.delete(keys);
                keys.clear();
            }
        }
        if (!keys.isEmpty()) redisTemplate.delete(keys);
    }

    /**
     * 获取派单配置缓存。
     */
    public DispatchConfig getConfig(
            Long schoolId,
            Long campusId) {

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
                DispatchConfig.class
        );
    }

    /**
     * 写入派单配置缓存。
     */
    public void putConfig(
            DispatchConfig config) {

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
                                safeSeconds(
                                        dispatchProperties
                                                .getCache()
                                                .getConfigTtlSeconds(),
                                        1800
                                )
                        )
                );
    }

    /**
     * 删除派单配置缓存。
     */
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

    /**
     * 获取订单候选跑腿员缓存。
     */
    public DispatchCandidateListVO getCandidateList(
            Long orderId,
            Integer limit) {

        Object cached =
                redisTemplate.opsForValue()
                        .get(
                                keyBuilder.candidateKey(
                                        orderId,
                                        limit
                                )
                        );

        return convert(
                cached,
                DispatchCandidateListVO.class
        );
    }

    /**
     * 写入订单候选跑腿员缓存。
     */
    public void putCandidateList(
            Long orderId,
            Integer limit,
            DispatchCandidateListVO vo) {

        if (orderId == null || vo == null) {
            return;
        }

        redisTemplate.opsForValue()
                .set(
                        keyBuilder.candidateKey(
                                orderId,
                                limit
                        ),
                        vo,
                        Duration.ofSeconds(
                                safeSeconds(
                                        dispatchProperties
                                                .getCache()
                                                .getCandidateTtlSeconds(),
                                        60
                                )
                        )
                );
    }

    /**
     * 删除订单候选跑腿员缓存。
     */
    public void evictCandidateList(
            Long orderId,
            Integer limit) {

        redisTemplate.delete(
                keyBuilder.candidateKey(
                        orderId,
                        limit
                )
        );
    }

    /**
     * 删除某个订单的全部候选缓存。
     *
     * 例如：
     * DISPATCH:CANDIDATES:1001:10
     * DISPATCH:CANDIDATES:1001:20
     * 都会被删除。
     */
    public void evictAllCandidateListByOrder(
            Long orderId) {

        if (orderId == null) {
            return;
        }

        deleteByPattern(
                keyBuilder.candidatePrefix(orderId)
                        + "*"
        );
    }

    /**
     * 获取跑腿员推荐订单缓存。
     */
    public RunnerOrderRecommendationListVO getRecommendationList(
            Long runnerId,
            Integer limit) {

        Object cached =
                redisTemplate.opsForValue()
                        .get(
                                keyBuilder.recommendationKey(
                                        runnerId,
                                        limit
                                )
                        );

        return convert(
                cached,
                RunnerOrderRecommendationListVO.class
        );
    }

    /**
     * 写入跑腿员推荐订单缓存。
     */
    public void putRecommendationList(
            Long runnerId,
            Integer limit,
            RunnerOrderRecommendationListVO vo) {

        if (runnerId == null || vo == null) {
            return;
        }

        redisTemplate.opsForValue()
                .set(
                        keyBuilder.recommendationKey(
                                runnerId,
                                limit
                        ),
                        vo,
                        Duration.ofSeconds(
                                safeSeconds(
                                        dispatchProperties
                                                .getCache()
                                                .getRecommendationTtlSeconds(),
                                        60
                                )
                        )
                );
    }

    /**
     * 删除跑腿员推荐订单缓存。
     */
    public void evictRecommendationList(
            Long runnerId,
            Integer limit) {

        redisTemplate.delete(
                keyBuilder.recommendationKey(
                        runnerId,
                        limit
                )
        );
    }

    /**
     * 删除某个跑腿员的全部推荐缓存。
     *
     * 例如：
     * DISPATCH:RECOMMENDATIONS:2001:10
     * DISPATCH:RECOMMENDATIONS:2001:20
     * 都会被删除。
     */
    public void evictAllRecommendationListByRunner(
            Long runnerId) {

        if (runnerId == null) {
            return;
        }

        deleteByPattern(
                keyBuilder.recommendationPrefix(runnerId)
                        + "*"
        );
    }

    /**
     * 尝试获取订单派单锁。
     *
     * true：获取成功，可以启动派单。
     * false：短时间内已经派单过，应该拒绝或跳过。
     */
    public boolean tryAcquireDispatchLock(
            Long orderId) {

        if (orderId == null) {
            return false;
        }

        Boolean success =
                redisTemplate.opsForValue()
                        .setIfAbsent(
                                keyBuilder.dispatchLockKey(orderId),
                                "1",
                                Duration.ofSeconds(
                                        safeSeconds(
                                                dispatchProperties
                                                        .getCache()
                                                        .getDispatchLockTtlSeconds(),
                                                30
                                        )
                                )
                        );

        return Boolean.TRUE.equals(success);
    }

    /**
     * 删除订单派单锁。
     *
     * 通常只在异常补偿或测试场景使用。
     */
    public void evictDispatchLock(
            Long orderId) {

        if (orderId == null) {
            return;
        }

        redisTemplate.delete(
                keyBuilder.dispatchLockKey(orderId)
        );
    }

    /**
     * 尝试获取推荐反馈锁。
     */
    public boolean tryAcquireFeedbackLock(
            Long runnerId,
            Long recommendationId) {

        if (runnerId == null || recommendationId == null) {
            return false;
        }

        Boolean success =
                redisTemplate.opsForValue()
                        .setIfAbsent(
                                keyBuilder.feedbackLockKey(
                                        runnerId,
                                        recommendationId
                                ),
                                "1",
                                Duration.ofSeconds(
                                        safeSeconds(
                                                dispatchProperties
                                                        .getCache()
                                                        .getFeedbackLockTtlSeconds(),
                                                10
                                        )
                                )
                        );

        return Boolean.TRUE.equals(success);
    }

    /**
     * 缓存派单任务进度。
     */
    public void putTaskProgress(
            DispatchTaskVO taskVO) {

        if (taskVO == null
                || taskVO.getTaskNo() == null
                || taskVO.getTaskNo().isBlank()) {
            return;
        }

        redisTemplate.opsForValue()
                .set(
                        keyBuilder.taskProgressKey(
                                taskVO.getTaskNo()
                        ),
                        taskVO,
                        Duration.ofMinutes(30)
                );
    }

    /**
     * 获取派单任务进度。
     */
    public DispatchTaskVO getTaskProgress(
            String taskNo) {

        if (taskNo == null || taskNo.isBlank()) {
            return null;
        }

        Object cached =
                redisTemplate.opsForValue()
                        .get(
                                keyBuilder.taskProgressKey(taskNo)
                        );

        return convert(
                cached,
                DispatchTaskVO.class
        );
    }

    private int safeSeconds(
            Integer seconds,
            int defaultValue) {

        if (seconds == null || seconds <= 0) {
            return defaultValue;
        }

        return seconds;
    }

    /**
     * 按 pattern 删除 Redis Key。
     *
     * 当前项目体量下使用 keys 可以接受。
     * 如果以后线上数据量很大，可以替换成 scan。
     */
    private void deleteByPattern(
            String pattern) {

        if (pattern == null || pattern.isBlank()) {
            return;
        }

        Set<String> keys =
                redisTemplate.keys(pattern);

        if (!CollectionUtils.isEmpty(keys)) {
            redisTemplate.delete(keys);
        }
    }

    private <T> T convert(
            Object value,
            Class<T> targetType) {

        if (value == null) {
            return null;
        }

        if (targetType.isInstance(value)) {
            return targetType.cast(value);
        }

        return objectMapper.convertValue(
                value,
                targetType
        );
    }
}
