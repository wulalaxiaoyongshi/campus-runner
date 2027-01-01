package com.campus.runner.modules.ai.operations.stream;

/**
 * 查询编排器向 SSE 层发布业务阶段事件的稳定端口。
 */
public interface OpsAiStreamEventPublisher {

    void plan(Object data);

    void toolCall(Object data);

    void data(Object data);

    void analysisDelta(String text);

    void chart(Object data);

    void done(Object data);

    boolean isCancelled();

    void throwIfCancelled();
}
