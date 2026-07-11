package com.campus.runner.modules.dispatch.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 智能派单模块配置。
 *
 * 对应 application.yml：
 *
 * campus-runner:
 *   dispatch:
 *     cache:
 *     mq:
 *     rule:
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.dispatch")
public class DispatchProperties {

    /**
     * Redis 缓存配置。
     */
    private Cache cache = new Cache();

    /**
     * MQ 配置。
     */
    private Mq mq = new Mq();

    /**
     * 规则引擎兜底配置。
     */
    private Rule rule = new Rule();

    @Data
    public static class Cache {

        /**
         * 派单配置缓存 TTL。
         */
        private Integer configTtlSeconds = 1800;

        /**
         * 候选跑腿员缓存 TTL。
         */
        private Integer candidateTtlSeconds = 60;

        /**
         * 推荐列表缓存 TTL。
         */
        private Integer recommendationTtlSeconds = 60;

        /**
         * 订单派单锁 TTL。
         */
        private Integer dispatchLockTtlSeconds = 30;

        /**
         * 推荐反馈锁 TTL。
         */
        private Integer feedbackLockTtlSeconds = 10;
    }

    @Data
    public static class Mq {

        /**
         * 自动派单 Topic。
         */
        private String autoDispatchTopic = "dispatch_auto_topic";

        /**
         * 自动派单 Tag。
         */
        private String autoDispatchTag = "DISPATCH_AUTO_START";

        /**
         * 自动派单消费者组。
         */
        private String autoDispatchConsumerGroup =
                "dispatch-auto-consumer-group";
    }

    @Data
    public static class Rule {

        /**
         * 默认候选人数。
         */
        private Integer defaultMaxCandidateCount = 10;

        /**
         * 默认最大派单距离。
         */
        private Integer defaultMaxDispatchDistanceMeters = 3000;

        /**
         * 默认推荐数量。
         */
        private Integer defaultRecommendLimit = 10;
    }
}