package com.campus.runner.modules.ai.operations.stream.model;

import com.campus.runner.modules.ai.operations.stream.OpsAiCancellationToken;

import java.util.function.Consumer;

public interface DeepSeekStreamingClient {

    DeepSeekStreamUsage stream(
            DeepSeekStreamRequest request,
            OpsAiCancellationToken cancellationToken,
            Consumer<DeepSeekStreamChunk> chunkConsumer
    );
}
