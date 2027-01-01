package com.campus.runner.modules.ai.operations.export;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 消费者只接消息并委托 Service。
 *
 * <p>业务失败不直接抛给 RocketMQ 快速重试，
 * 由 ai_ops_export_job 状态和补偿扫描控制重试节奏。</p>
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
        topic = "${campus-runner.ai.operations.export.topic:campus_runner_ai_ops_export}",
        consumerGroup = "${campus-runner.ai.operations.export.consumer-group:campus-runner-ai-ops-export-consumer-group}",
        selectorExpression = "${campus-runner.ai.operations.export.tag:OPS_AI_EXPORT_REQUESTED}"
)
public class OpsAiExportRocketMqConsumer
        implements RocketMQListener<MessageExt> {

    private final OpsAiExportConsumeService consumeService;

    @Override
    public void onMessage(MessageExt messageExt) {
        OpsAiExportConsumeResult result =
                consumeService.consume(messageExt);

        if (result.success()) {
            log.info(
                    "运营AI导出消息消费完成，jobId={}, fileId={}, skipped={}, message={}",
                    result.jobId(),
                    result.fileId(),
                    result.skipped(),
                    result.message()
            );
            return;
        }

        log.warn(
                "运营AI导出消息消费未成功，jobId={}, skipped={}, message={}",
                result.jobId(),
                result.skipped(),
                result.message()
        );
    }
}
