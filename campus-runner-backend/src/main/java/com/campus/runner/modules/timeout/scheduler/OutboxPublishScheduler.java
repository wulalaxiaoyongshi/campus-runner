package com.campus.runner.modules.timeout.scheduler;

import com.campus.runner.modules.timeout.config.OrderTimeoutRocketMqProperties;
import com.campus.runner.modules.timeout.service.OutboxEventPublishService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Outbox 事件发布扫描器。
 *
 * 工作方式：
 * 1. 每隔几秒扫描待发布、发布失败且到重试时间的事件。
 * 2. 调用发布服务发送 RocketMQ 延时消息。
 * 3. 每条事件独立事务，避免一条失败影响整批。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "campus-runner.rocketmq.order-timeout",
        name = "outbox-publish-enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class OutboxPublishScheduler {

    private final OutboxEventPublishService outboxEventPublishService;

    private final OrderTimeoutRocketMqProperties properties;

    @Scheduled(
            fixedDelayString =
                    "${campus-runner.rocketmq.order-timeout.outbox-publish-fixed-delay-ms:5000}"
    )
    public void publishOutboxEvents() {

        int limit =
                properties.getOutboxPublishBatchSize() == null
                        ? 50
                        : properties.getOutboxPublishBatchSize();

        try {
            int handledCount =
                    outboxEventPublishService
                            .publishDueEvents(limit);

            if (handledCount > 0) {
                log.info(
                        "Outbox发布扫描完成，handledCount={}",
                        handledCount
                );
            }

        } catch (Exception exception) {
            log.error(
                    "Outbox发布扫描异常",
                    exception
            );
        }
    }
}