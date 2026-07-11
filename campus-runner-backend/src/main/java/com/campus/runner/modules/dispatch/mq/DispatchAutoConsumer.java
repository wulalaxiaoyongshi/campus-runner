package com.campus.runner.modules.dispatch.mq;

import com.campus.runner.modules.dispatch.mq.message.DispatchAutoStartMessage;
import com.campus.runner.modules.dispatch.service.DispatchAsyncTaskService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 智能派单 RocketMQ 消费者。
 *
 * 消费流程：
 * 1. Outbox 扫描器把 outbox_event 发送到 RocketMQ。
 * 2. 当前 Consumer 收到消息。
 * 3. 反序列化为 DispatchAutoStartMessage。
 * 4. 调用 DispatchAsyncTaskService 执行自动派单。
 *
 * 注意：
 * 这里消费 String，因为 outbox_event.event_payload 本身就是 JSON 字符串。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@RocketMQMessageListener(
        consumerGroup = "${campus-runner.dispatch.mq.auto-dispatch-consumer-group:dispatch-auto-consumer-group}",
        topic = "${campus-runner.dispatch.mq.auto-dispatch-topic:dispatch_auto_topic}",
        selectorExpression = "${campus-runner.dispatch.mq.auto-dispatch-tag:DISPATCH_AUTO_START}"
)
public class DispatchAutoConsumer
        implements RocketMQListener<String> {

    private final DispatchAsyncTaskService dispatchAsyncTaskService;

    private final ObjectMapper objectMapper;

    @Override
    public void onMessage(
            String messageJson) {

        if (!StringUtils.hasText(messageJson)) {
            log.warn("收到空的自动派单消息，忽略");
            return;
        }

        DispatchAutoStartMessage message;

        try {
            message =
                    objectMapper.readValue(
                            messageJson,
                            DispatchAutoStartMessage.class
                    );

        } catch (Exception exception) {
            log.error(
                    "自动派单消息反序列化失败，messageJson={}",
                    messageJson,
                    exception
            );

            /*
             * 消息格式错误，重试也没意义。
             * 这里直接 return，不抛异常，避免 MQ 无限重试。
             */
            return;
        }

        try {
            dispatchAsyncTaskService.executeAutoDispatch(
                    message
            );

        } catch (Exception exception) {
            log.error(
                    "自动派单消费者执行异常，taskId={}, orderId={}",
                    message.getTaskId(),
                    message.getOrderId(),
                    exception
            );

            /*
             * executeAutoDispatch 内部已经会把失败原因写回 dispatch_task。
             * 这里不继续抛出，避免 RocketMQ 反复重投导致重复执行。
             */
        }
    }
}