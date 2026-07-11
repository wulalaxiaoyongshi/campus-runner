package com.campus.runner.modules.ai.service;

import com.campus.runner.modules.ai.vo.AiKnowledgeIndexConsumeResultVO;
import org.apache.rocketmq.common.message.MessageExt;

/**
 * P12 知识库索引 MQ 消费服务。
 */
public interface AiKnowledgeIndexConsumeService {

    /**
     * 消费知识库索引消息。
     */
    AiKnowledgeIndexConsumeResultVO consume(
            MessageExt messageExt
    );
}