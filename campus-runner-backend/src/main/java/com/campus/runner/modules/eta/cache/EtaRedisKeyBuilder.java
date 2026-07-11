package com.campus.runner.modules.eta.cache;

import org.springframework.stereotype.Component;

/**
 * ETA Redis Key 构造器。
 *
 * 为什么单独建这个类：
 * 1. 避免 Redis key 到处手写，写错很难排查。
 * 2. 后续改 key 前缀，只改这里。
 * 3. 保证 key 命名统一。
 */
@Component
public class EtaRedisKeyBuilder {

    /**
     * ETA 配置缓存。
     *
     * 示例：
     * ETA:CONFIG:1:1
     */
    public String configKey(Long schoolId, Long campusId) {

        return "ETA:CONFIG:" + schoolId + ":" + campusId;
    }

    /**
     * 订单最新 ETA 缓存。
     *
     * 示例：
     * ETA:LATEST:1001
     */
    public String latestEtaKey(Long orderId) {

        return "ETA:LATEST:" + orderId;
    }

    /**
     * 下单前估算 ETA 短缓存。
     *
     * 示例：
     * ETA:PRE_ESTIMATE:8:sha256hash
     */
    public String preEstimateKey(Long userId, String requestHash) {

        return "ETA:PRE_ESTIMATE:" + userId + ":" + requestHash;
    }

    /**
     * 订单 ETA 重算锁。
     *
     * 示例：
     * ETA:RECALCULATE:LOCK:1001
     *
     * 作用：
     * 防止跑腿员位置频繁上报时，短时间内重复触发 ETA 重算。
     */
    public String recalculateLockKey(Long orderId) {

        return "ETA:RECALCULATE:LOCK:" + orderId;
    }

    /**
     * 回测任务进度缓存。
     *
     * 示例：
     * ETA:BACKTEST:PROGRESS:ETABT20260703123456
     */
    public String backtestProgressKey(String jobNo) {

        return "ETA:BACKTEST:PROGRESS:" + jobNo;
    }
}