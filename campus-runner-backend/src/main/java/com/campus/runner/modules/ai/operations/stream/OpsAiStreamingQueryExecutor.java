package com.campus.runner.modules.ai.operations.stream;

import com.campus.runner.modules.ai.dto.OpsAiQueryRequest;

/**
 * 第四批查询持久化与第三批模型编排对 SSE 层暴露的稳定端口。
 */
public interface OpsAiStreamingQueryExecutor {

    void execute(
            Long sessionId,
            String idempotencyKey,
            OpsAiQueryRequest request,
            OpsAiStreamEventPublisher publisher,
            OpsAiCancellationToken cancellationToken
    ) throws Exception;
}
