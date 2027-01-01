package com.campus.runner.modules.ai.operations.stream;

@FunctionalInterface
public interface OpsAiStreamTask {

    void execute(
            OpsAiStreamEventPublisher publisher,
            OpsAiCancellationToken cancellationToken
    ) throws Exception;
}
