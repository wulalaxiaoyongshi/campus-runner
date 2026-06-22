package com.campus.runner.modules.timeout.mq;

import com.campus.runner.modules.timeout.service.OrderTimeoutConsumeService;
import com.campus.runner.modules.timeout.vo.OrderTimeoutConsumeResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 订单超时 RocketMQ 消费者。
 *
 * 重要说明：
 * 1. 这里不直接写业务逻辑，只委托给 OrderTimeoutConsumeService。
 * 2. 消费失败不主动抛给 RocketMQ 反复重试。
 * 3. 失败任务由 order_timeout_task 状态、补偿扫描和后台重试接口处理。
 *
 * 为什么不抛异常给 RocketMQ：
 * 1. RocketMQ 可能快速反复投递，导致数据库压力增大。
 * 2. 本项目已经有 order_timeout_task.retry_count / DEAD_LETTER 状态。
 * 3. 失败可进入 P01 监控告警，后台可人工重试。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "campus-runner.rocketmq",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true
)
@RocketMQMessageListener(
        topic = "${campus-runner.rocketmq.order-timeout.topic:campus_runner_order_timeout}",
        consumerGroup = "${campus-runner.rocketmq.order-timeout.consumer-group:campus-runner-order-timeout-consumer-group}",
        selectorExpression = "${campus-runner.rocketmq.order-timeout.tag:ORDER_WAIT_PAY_TIMEOUT}"
)
public class OrderTimeoutRocketMqConsumer
        implements RocketMQListener<MessageExt> {

    private final OrderTimeoutConsumeService orderTimeoutConsumeService;

    @Override
    public void onMessage(MessageExt messageExt) {

        OrderTimeoutConsumeResultVO result =
                orderTimeoutConsumeService.consume(
                        messageExt
                );

        if (Boolean.TRUE.equals(result.getSuccess())) {
            log.info(
                    "订单超时消息消费完成，taskId={}, orderNo={}, skipped={}, orderClosed={}, message={}",
                    result.getTaskId(),
                    result.getOrderNo(),
                    result.getSkipped(),
                    result.getOrderClosed(),
                    result.getMessage()
            );
            return;
        }

        log.warn(
                "订单超时消息消费未成功，taskId={}, orderNo={}, message={}",
                result.getTaskId(),
                result.getOrderNo(),
                result.getMessage()
        );
    }
}