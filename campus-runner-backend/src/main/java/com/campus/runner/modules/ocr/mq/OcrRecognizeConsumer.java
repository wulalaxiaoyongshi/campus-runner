package com.campus.runner.modules.ocr.mq;

import com.campus.runner.modules.ocr.service.OcrRecognizeConsumeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * OCR 识别 RocketMQ 消费者。
 *
 * 说明：
 * 1. 这里不直接写 OCR 业务逻辑。
 * 2. 只解析消息，然后委托给 OcrRecognizeConsumeService。
 * 3. 消费失败不主动抛给 RocketMQ 无限重试。
 * 4. 失败状态写入 ocr_job，后续用户/管理员可以 retry/reprocess。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "campus-runner.ocr.mq",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true
)
@RocketMQMessageListener(
        topic = "${campus-runner.ocr.mq.topic:campus_runner_ocr_recognize}",
        consumerGroup = "${campus-runner.ocr.mq.consumer-group:campus-runner-ocr-recognize-consumer-group}",
        selectorExpression = "${campus-runner.ocr.mq.recognize-tag:OCR_RECOGNIZE_START}"
)
public class OcrRecognizeConsumer implements RocketMQListener<MessageExt> {

    private final OcrRecognizeConsumeService ocrRecognizeConsumeService;

    @Override
    public void onMessage(MessageExt message) {
        String payloadJson =
                new String(
                        message.getBody(),
                        StandardCharsets.UTF_8
                );

        try {
            ocrRecognizeConsumeService.consume(
                    payloadJson,
                    message.getMsgId(),
                    message.getKeys()
            );

        } catch (Exception exception) {
            /*
             * 不继续向 RocketMQ 抛异常。
             *
             * 原因：
             * 1. 本项目用 ocr_job.status 记录最终失败状态。
             * 2. 重试动作由用户 retry 或后台 reprocess 触发。
             * 3. 避免 RocketMQ 快速重复投递导致 OCR.space 被刷爆。
             */
            log.error(
                    "OCR识别消息消费异常，msgId={}, keys={}, body={}",
                    message.getMsgId(),
                    message.getKeys(),
                    payloadJson,
                    exception
            );
        }
    }
}