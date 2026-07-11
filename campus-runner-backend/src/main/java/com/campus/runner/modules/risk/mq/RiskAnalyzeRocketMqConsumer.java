package com.campus.runner.modules.risk.mq;

import com.campus.runner.modules.risk.mq.message.RiskAnalyzeMessage;
import com.campus.runner.modules.risk.service.RiskAsyncAnalyzeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * P09 风控异步分析 RocketMQ 消费者。
 *
 * 消费来源：
 * 1. 设备上下文上报；
 * 2. 后续订单取消、退款、投诉等业务事件。
 *
 * 说明：
 * 当前 selectorExpression = "*"，
 * 表示接收 risk_analyze_topic 下所有风控分析 Tag。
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
        topic = "${campus-runner.risk.mq.analyze-topic:risk_analyze_topic}",
        consumerGroup = "${campus-runner.risk.mq.analyze-consumer-group:risk-analyze-consumer-group}",
        selectorExpression = "*"
)
public class RiskAnalyzeRocketMqConsumer
        implements RocketMQListener<MessageExt> {

    private final ObjectMapper objectMapper;

    private final RiskAsyncAnalyzeService riskAsyncAnalyzeService;

    @Override
    public void onMessage(MessageExt messageExt) {

        String body =
                new String(
                        messageExt.getBody(),
                        StandardCharsets.UTF_8
                );

        RiskAnalyzeMessage message;

        try {
            message =
                    objectMapper.readValue(
                            body,
                            RiskAnalyzeMessage.class
                    );

        } catch (Exception exception) {
            /*
             * JSON 格式错误属于不可恢复错误。
             * 这里直接记录日志，不抛异常，避免 MQ 无限重试脏消息。
             */
            log.error(
                    "风控分析消息反序列化失败，msgId={}, keys={}, body={}",
                    messageExt.getMsgId(),
                    messageExt.getKeys(),
                    body,
                    exception
            );
            return;
        }

        try {
            riskAsyncAnalyzeService.analyze(
                    message
            );

            log.info(
                    "风控分析消息消费完成，msgId={}, keys={}, sourceType={}, triggerEventType={}, userId={}, orderId={}",
                    messageExt.getMsgId(),
                    messageExt.getKeys(),
                    message.getSourceType(),
                    message.getTriggerEventType(),
                    message.getUserId(),
                    message.getOrderId()
            );

        } catch (Exception exception) {
            /*
             * 业务异常可能是数据库短暂不可用、并发冲突等。
             * 这里抛出异常交给 RocketMQ 重试。
             */
            log.error(
                    "风控分析消息消费失败，msgId={}, keys={}, sourceType={}, triggerEventType={}, userId={}, orderId={}",
                    messageExt.getMsgId(),
                    messageExt.getKeys(),
                    message.getSourceType(),
                    message.getTriggerEventType(),
                    message.getUserId(),
                    message.getOrderId(),
                    exception
            );

            throw exception;
        }
    }
}