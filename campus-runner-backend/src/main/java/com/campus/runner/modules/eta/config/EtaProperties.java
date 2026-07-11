package com.campus.runner.modules.eta.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * ETA 模块配置。
 *
 * 对应 application.yml：
 * campus-runner.eta.*
 *
 * 这里放的是技术配置：
 * 1. Redis 缓存 TTL。
 * 2. RocketMQ Topic / Tag。
 *
 * 业务配置不要放这里。
 * 例如兜底取件时间、每公里分钟数，应放在 eta_config 表，
 * 因为后台管理员需要在线修改。
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.eta")
public class EtaProperties {

    /**
     * Redis 缓存配置。
     */
    private Cache cache = new Cache();

    /**
     * MQ 配置。
     */
    private Mq mq = new Mq();

    @Data
    public static class Cache {

        /**
         * ETA 配置缓存时间，单位秒。
         */
        private Long configTtlSeconds = 1800L;

        /**
         * 订单最新 ETA 缓存时间，单位秒。
         */
        private Long latestEtaTtlSeconds = 60L;

        /**
         * 下单前估算 ETA 短缓存时间，单位秒。
         */
        private Long preEstimateTtlSeconds = 120L;

        /**
         * 回测任务进度缓存时间，单位秒。
         */
        private Long backtestProgressTtlSeconds = 3600L;
    }

    @Data
    public static class Mq {

        /**
         * ETA 回测任务 Topic。
         */
        private String backtestTopic = "eta_backtest_topic";

        /**
         * ETA 订单重算 Topic。
         */
        private String recalculateTopic = "eta_recalculate_topic";

        /**
         * 回测任务 Tag。
         */
        private String backtestTag = "ETA_BACKTEST_START";

        /**
         * 订单 ETA 重算 Tag。
         */
        private String recalculateTag = "ETA_ORDER_RECALCULATE";
    }
}