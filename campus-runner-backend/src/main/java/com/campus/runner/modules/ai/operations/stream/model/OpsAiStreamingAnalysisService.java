package com.campus.runner.modules.ai.operations.stream.model;

import com.campus.runner.modules.ai.operations.stream.OpsAiCancellationToken;
import com.campus.runner.modules.ai.operations.stream.OpsAiStreamEventPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 将模型 Token 增量转发为 analysis_delta，同时累计最终文本。
 */
@Service
@RequiredArgsConstructor
public class OpsAiStreamingAnalysisService {

    private final DeepSeekStreamingClient streamingClient;

    public StreamingAnalysisResult generate(
            DeepSeekStreamRequest request,
            OpsAiStreamEventPublisher publisher,
            OpsAiCancellationToken cancellationToken
    ) {
        StringBuilder answer = new StringBuilder();

        DeepSeekStreamUsage usage = streamingClient.stream(
                request,
                cancellationToken,
                chunk -> {
                    cancellationToken.throwIfCancelled();

                    if (chunk.text() == null
                            || chunk.text().isEmpty()) {
                        return;
                    }

                    answer.append(chunk.text());
                    publisher.analysisDelta(chunk.text());
                }
        );

        return new StreamingAnalysisResult(
                answer.toString(),
                usage.promptTokens(),
                usage.completionTokens(),
                usage.finishReason()
        );
    }

    public record StreamingAnalysisResult(
            String answer,
            int promptTokens,
            int completionTokens,
            String finishReason
    ) {
    }
}
