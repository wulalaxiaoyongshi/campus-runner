package com.campus.runner.modules.eta.mq.consumer;

import com.campus.runner.modules.eta.mq.message.EtaOrderRecalculateMessage;
import com.campus.runner.modules.eta.service.EtaAsyncTaskService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * 订单 ETA 重算消费者。
 *
 * 消费 Topic：
 * eta_recalculate_topic
 *
 * 消费 Tag：
 * ETA_ORDER_RECALCULATE
 *
 * 使用场景：
 * 1. 订单创建后。
 * 2. 跑腿员接单后。
 * 3. 跑腿员取件后。
 * 4. 跑腿员位置变化超过阈值后。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@RocketMQMessageListener(
        topic = "${campus-runner.eta.mq.recalculate-topic:eta_recalculate_topic}",
        selectorExpression = "${campus-runner.eta.mq.recalculate-tag:ETA_ORDER_RECALCULATE}",
        consumerGroup = "${campus-runner.eta.mq.recalculate-consumer-group:eta-recalculate-consumer-group}"
)
public class EtaOrderRecalculateConsumer
        implements RocketMQListener<String> {

    private final ObjectMapper objectMapper;

    private final EtaAsyncTaskService etaAsyncTaskService;

    @Override
    public void onMessage(
            String messageBody) {

        try {
            EtaOrderRecalculateMessage message =
                    objectMapper.readValue(
                            messageBody,
                            EtaOrderRecalculateMessage.class
                    );

            log.info(
                    "收到订单ETA重算消息，eventId={}, orderId={}, triggerType={}",
                    message.getEventId(),
                    message.getOrderId(),
                    message.getTriggerType()
            );

            etaAsyncTaskService.recalculateOrderEta(message);

            log.info(
                    "订单ETA重算完成，eventId={}, orderId={}",
                    message.getEventId(),
                    message.getOrderId()
            );

        } catch (Exception exception) {
            log.error(
                    "订单ETA重算消费失败，messageBody={}",
                    messageBody,
                    exception
            );

            throw new RuntimeException(
                    "订单ETA重算消费失败",
                    exception
            );
        }
    }
}