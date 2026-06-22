package com.campus.runner.modules.timeout.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 订单超时 RocketMQ 配置属性。
 *
 * 对应配置：
 * campus-runner.rocketmq.order-timeout.*
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.rocketmq.order-timeout")
public class OrderTimeoutRocketMqProperties {

    /**
     * 订单超时 Topic。
     */
    private String topic = "campus_runner_order_timeout";

    /**
     * 订单超时 Tag。
     */
    private String tag = "ORDER_WAIT_PAY_TIMEOUT";

    /**
     * 消费者组。
     */
    private String consumerGroup =
            "campus-runner-order-timeout-consumer-group";

    /**
     * 生产者组。
     */
    private String producerGroup =
            "campus-runner-order-timeout-producer-group";

    /**
     * 发布失败后的重试间隔，单位秒。
     */
    private Integer publishRetryIntervalSeconds = 30;

    /**
     * 单条 Outbox 最大发布重试次数。
     */
    private Integer maxPublishRetryCount = 5;

    /**
     * 超时任务最大处理重试次数。
     */
    private Integer maxTaskRetryCount = 5;

    /**
     * 补偿扫描窗口，单位分钟。
     */
    private Integer compensationScanWindowMinutes = 120;

    /**
     * 是否启用 Outbox 扫描发布。
     */
    private Boolean outboxPublishEnabled = true;

    /**
     * Outbox 扫描间隔，单位毫秒。
     */
    private Long outboxPublishFixedDelayMs = 5000L;

    /**
     * 单次扫描发布条数。
     */
    private Integer outboxPublishBatchSize = 50;

    /**
     * RocketMQ 发送超时时间，单位毫秒。
     */
    private Long sendTimeoutMs = 3000L;
}