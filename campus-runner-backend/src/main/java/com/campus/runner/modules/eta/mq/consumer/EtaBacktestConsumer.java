package com.campus.runner.modules.eta.mq.consumer;

import com.campus.runner.modules.eta.mq.message.EtaBacktestStartMessage;
import com.campus.runner.modules.eta.service.EtaAsyncTaskService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * ETA 回测任务消费者。
 *
 * 消费 Topic：
 * eta_backtest_topic
 *
 * 消费 Tag：
 * ETA_BACKTEST_START
 *
 * 消息来源：
 * 1. AdminEtaServiceImpl 写 eta_backtest_job。
 * 2. EtaOutboxEventWriter 写 outbox_event。
 * 3. OutboxPublishScheduler 投递 RocketMQ。
 * 4. 当前消费者收到消息后执行回测。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@RocketMQMessageListener(
        topic = "${campus-runner.eta.mq.backtest-topic:eta_backtest_topic}",
        selectorExpression = "${campus-runner.eta.mq.backtest-tag:ETA_BACKTEST_START}",
        consumerGroup = "${campus-runner.eta.mq.backtest-consumer-group:eta-backtest-consumer-group}"
)
public class EtaBacktestConsumer
        implements RocketMQListener<String> {

    private final ObjectMapper objectMapper;

    private final EtaAsyncTaskService etaAsyncTaskService;

    @Override
    public void onMessage(
            String messageBody) {

        try {
            EtaBacktestStartMessage message =
                    objectMapper.readValue(
                            messageBody,
                            EtaBacktestStartMessage.class
                    );

            log.info(
                    "收到ETA回测任务消息，jobId={}, jobNo={}",
                    message.getJobId(),
                    message.getJobNo()
            );

            etaAsyncTaskService.executeBacktest(message);

            log.info(
                    "ETA回测任务处理完成，jobId={}, jobNo={}",
                    message.getJobId(),
                    message.getJobNo()
            );

        } catch (Exception exception) {
            log.error(
                    "ETA回测任务消费失败，messageBody={}",
                    messageBody,
                    exception
            );

            /*
             * 抛出异常让 RocketMQ 感知消费失败。
             *
             * 注意：
             * executeBacktest 内部已经会把任务标记 FAILED。
             * RocketMQ 后续重投时，服务会根据任务状态做幂等返回。
             */
            throw new RuntimeException(
                    "ETA回测任务消费失败",
                    exception
            );
        }
    }
}