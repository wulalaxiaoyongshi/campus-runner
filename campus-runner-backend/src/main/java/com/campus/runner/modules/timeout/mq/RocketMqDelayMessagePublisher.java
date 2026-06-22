package com.campus.runner.modules.timeout.mq;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.timeout.config.OrderTimeoutRocketMqProperties;
import lombok.RequiredArgsConstructor;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.apache.rocketmq.spring.support.RocketMQHeaders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.ZoneId;

/**
 * RocketMQ 延时消息发布器。
 *
 * 使用 RocketMQ 5.x Timer Message。
 *
 * 注意：
 * RocketMQTemplate 的方法名是 syncSendDeliverTimeMills，
 * 这里 Mills 是 RocketMQ Spring API 里的原始拼写。
 */
@Component
@RequiredArgsConstructor
public class RocketMqDelayMessagePublisher
        implements DelayMessagePublisher {

    private final RocketMQTemplate rocketMQTemplate;

    private final OrderTimeoutRocketMqProperties properties;

    @Value("${campus-runner.business-time-zone:Asia/Shanghai}")
    private String businessTimeZone;

    @Override
    public DelayMessageSendResult sendDeliverTimeMessage(
            String topic,
            String tag,
            String keys,
            String payloadJson,
            java.time.LocalDateTime deliverTime) {

        if (!StringUtils.hasText(topic)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "RocketMQ Topic不能为空"
            );
        }

        if (!StringUtils.hasText(payloadJson)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "RocketMQ消息体不能为空"
            );
        }

        if (deliverTime == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "RocketMQ投递时间不能为空"
            );
        }

        String destination =
                buildDestination(topic, tag);

        long deliverTimeMillis =
                deliverTime
                        .atZone(resolveBusinessZone())
                        .toInstant()
                        .toEpochMilli();

        Message<String> message =
                MessageBuilder
                        .withPayload(payloadJson)
                        .setHeader(
                                RocketMQHeaders.KEYS,
                                keys
                        )
                        .build();

        try {
            SendResult sendResult =
                    rocketMQTemplate.syncSendDeliverTimeMills(
                            destination,
                            message,
                            deliverTimeMillis
                    );

            return DelayMessageSendResult.builder()
                    .messageId(sendResult.getMsgId())
                    .sendStatus(
                            sendResult.getSendStatus() == null
                                    ? null
                                    : sendResult.getSendStatus().name()
                    )
                    .topic(topic)
                    .tag(tag)
                    .keys(keys)
                    .build();

        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_TIMEOUT_MESSAGE_SEND_FAILED,
                    "RocketMQ延时消息发送失败：" + exception.getMessage()
            );
        }
    }

    private String buildDestination(
            String topic,
            String tag) {

        if (!StringUtils.hasText(tag)) {
            return topic;
        }

        return topic + ":" + tag;
    }

    private ZoneId resolveBusinessZone() {
        try {
            return ZoneId.of(businessTimeZone);
        } catch (Exception exception) {
            return ZoneId.systemDefault();
        }
    }
}