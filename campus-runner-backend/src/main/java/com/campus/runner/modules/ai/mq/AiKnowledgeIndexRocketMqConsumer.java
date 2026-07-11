package com.campus.runner.modules.ai.mq;

import com.campus.runner.modules.ai.service.AiKnowledgeIndexConsumeService;
import com.campus.runner.modules.ai.vo.AiKnowledgeIndexConsumeResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * P12 知识库索引 RocketMQ 消费者。
 *
 * 说明：
 * 1. 不在 Consumer 里直接写业务逻辑。
 * 2. Consumer 只负责接收 MQ 消息，然后委托给 Service。
 * 3. Service 内部根据 ai_index_job 状态做幂等判断。
 * 4. 失败不会主动抛给 RocketMQ 无限重试，失败状态落库到 ai_index_job。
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
        topic = "${campus-runner.ai.mq.knowledge-index-topic:ai_knowledge_index_topic}",
        consumerGroup = "${campus-runner.ai.mq.knowledge-index-consumer-group:ai-knowledge-index-consumer-group}",
        selectorExpression = "${campus-runner.ai.mq.knowledge-index-tag:AI_KNOWLEDGE_INDEX}"
)
public class AiKnowledgeIndexRocketMqConsumer
        implements RocketMQListener<MessageExt> {

    private final AiKnowledgeIndexConsumeService consumeService;

    @Override
    public void onMessage(MessageExt messageExt) {

        AiKnowledgeIndexConsumeResultVO result =
                consumeService.consume(
                        messageExt
                );

        if (Boolean.TRUE.equals(result.getSuccess())) {
            log.info(
                    "知识库索引消息消费完成，jobId={}, jobNo={}, documentId={}, versionId={}, skipped={}, totalChunks={}, message={}",
                    result.getJobId(),
                    result.getJobNo(),
                    result.getDocumentId(),
                    result.getVersionId(),
                    result.getSkipped(),
                    result.getTotalChunks(),
                    result.getMessage()
            );
            return;
        }

        log.warn(
                "知识库索引消息消费失败，jobId={}, jobNo={}, documentId={}, versionId={}, message={}",
                result.getJobId(),
                result.getJobNo(),
                result.getDocumentId(),
                result.getVersionId(),
                result.getMessage()
        );
    }
}