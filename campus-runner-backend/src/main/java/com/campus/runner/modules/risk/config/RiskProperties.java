package com.campus.runner.modules.risk.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * P09 风控模块配置。
 *
 * 对应 application.yml：
 *
 * campus-runner:
 *   risk:
 *     cache:
 *     mq:
 *     rule:
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.risk")
public class RiskProperties {

    private Cache cache = new Cache();

    private Mq mq = new Mq();

    private Rule rule = new Rule();

    @Data
    public static class Cache {

        /**
         * 风控规则缓存时间，单位秒。
         */
        private Long activeRulesTtlSeconds = 1800L;

        /**
         * 风险名单缓存时间，单位秒。
         */
        private Long blacklistTtlSeconds = 600L;

        /**
         * 设备上下文缓存时间，单位秒。
         */
        private Long deviceContextTtlSeconds = 1800L;

        /**
         * 风控统计缓存时间，单位秒。
         */
        private Long statisticsTtlSeconds = 60L;

        /**
         * 申诉提交短锁时间，单位秒。
         */
        private Long appealLockTtlSeconds = 10L;

        /**
         * 设备上下文上报限频时间，单位秒。
         */
        private Long deviceContextReportLockTtlSeconds = 10L;
    }

    @Data
    public static class Mq {

        /**
         * 风控异步分析 Topic。
         */
        private String analyzeTopic = "risk_analyze_topic";

        /**
         * 设备上下文上报后触发分析。
         */
        private String deviceContextTag = "RISK_DEVICE_CONTEXT_REPORTED";

        /**
         * 订单行为触发风控分析。
         */
        private String orderEventTag = "RISK_ORDER_EVENT";

        /**
         * 支付退款行为触发风控分析。
         */
        private String paymentEventTag = "RISK_PAYMENT_EVENT";

        /**
         * 投诉行为触发风控分析。
         */
        private String complaintEventTag = "RISK_COMPLAINT_EVENT";

        /**
         * 风控分析消费者组。
         */
        private String analyzeConsumerGroup = "risk-analyze-consumer-group";

        /**
         * Outbox 最大发布重试次数。
         */
        private Integer maxPublishRetryCount = 5;
    }

    @Data
    public static class Rule {

        /**
         * 默认最大分页大小。
         */
        private Integer maxPageSize = 100;

        /**
         * 同设备多账号默认阈值。
         */
        private Integer defaultDeviceMultiAccountThreshold = 3;

        /**
         * 频繁取消默认阈值。
         */
        private Integer defaultCancelThreshold = 3;

        /**
         * 频繁退款默认阈值。
         */
        private Integer defaultRefundThreshold = 3;

        /**
         * 频繁投诉默认阈值。
         */
        private Integer defaultComplaintThreshold = 3;
    }
}