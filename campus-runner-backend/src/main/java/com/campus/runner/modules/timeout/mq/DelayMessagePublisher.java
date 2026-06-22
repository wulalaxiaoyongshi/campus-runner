package com.campus.runner.modules.timeout.mq;

import java.time.LocalDateTime;

/**
 * 延时消息发布接口。
 *
 * 为什么抽接口：
 * 1. 当前实现用 RocketMQ。
 * 2. 后续如果要切换 RabbitMQ、Redis Delay Queue，不影响业务服务。
 * 3. Outbox 发布服务只依赖接口，不关心具体 MQ。
 */
public interface DelayMessagePublisher {

    /**
     * 发送指定投递时间的延时消息。
     *
     * @param topic       Topic
     * @param tag         Tag
     * @param keys        RocketMQ Keys
     * @param payloadJson 消息 JSON
     * @param deliverTime 期望投递时间
     * @return 发送结果
     */
    DelayMessageSendResult sendDeliverTimeMessage(
            String topic,
            String tag,
            String keys,
            String payloadJson,
            LocalDateTime deliverTime
    );
}