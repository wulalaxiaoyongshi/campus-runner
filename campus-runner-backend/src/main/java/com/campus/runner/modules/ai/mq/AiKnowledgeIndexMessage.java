package com.campus.runner.modules.ai.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * P12 知识库索引 MQ 消息。
 *
 * 说明：
 * 1. HTTP 接口只创建 ai_index_job 和 outbox_event。
 * 2. Outbox 发布到 MQ 后，KnowledgeIndexConsumer 消费这个消息。
 * 3. 消费者根据 jobId 回查数据库，再执行切片、Embedding、写 Qdrant。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiKnowledgeIndexMessage {

    private Long jobId;

    private String jobNo;

    private Long documentId;

    private Long versionId;

    /**
     * PUBLISH / REINDEX。
     */
    private String jobType;

    private String requestId;

    private Long operatorId;
}