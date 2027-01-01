package com.campus.runner.modules.ai.operations.stream.model;

import com.campus.runner.modules.ai.operations.stream.OpsAiCancellationToken;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * DeepSeek/OpenAI 兼容的流式 Chat Completions 客户端。
 */
@Component
public class DeepSeekOpenAiCompatibleStreamingClient
        implements DeepSeekStreamingClient {

    private final WebClient webClient;

    private final ObjectMapper objectMapper;

    private final DeepSeekStreamProtocolDecoder decoder;

    private final MeterRegistry meterRegistry;

    public DeepSeekOpenAiCompatibleStreamingClient(
            @Qualifier("opsAiStreamingWebClient") WebClient webClient,
            ObjectMapper objectMapper,
            DeepSeekStreamProtocolDecoder decoder,
            MeterRegistry meterRegistry
    ) {
        this.webClient = webClient;
        this.objectMapper = objectMapper;
        this.decoder = decoder;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public DeepSeekStreamUsage stream(
            DeepSeekStreamRequest request,
            OpsAiCancellationToken cancellationToken,
            Consumer<DeepSeekStreamChunk> chunkConsumer
    ) {
        validate(request);

        Map<String, Object> body = buildBody(request);
        AtomicInteger promptTokens = new AtomicInteger(0);
        AtomicInteger completionTokens = new AtomicInteger(0);
        AtomicReference<String> finishReason =
                new AtomicReference<>();

        long started = System.nanoTime();

        Flux<String> lines = webClient.post()
                .uri(request.endpoint())
                .header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + request.apiKey()
                )
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .body(BodyInserters.fromValue(body))
                .retrieve()
                .onStatus(
                        status -> status.isError(),
                        response -> response.bodyToMono(String.class)
                                .defaultIfEmpty("")
                                .map(payload -> new IllegalStateException(
                                        "model http error "
                                                + response.statusCode().value()
                                                + ": "
                                                + safe(payload)
                                ))
                )
                .bodyToFlux(org.springframework.core.io.buffer.DataBuffer.class)
                .map(buffer -> {
                    try {
                        byte[] bytes = new byte[buffer.readableByteCount()];
                        buffer.read(bytes);
                        return new String(bytes, StandardCharsets.UTF_8);
                    } finally {
                        DataBufferUtils.release(buffer);
                    }
                })
                .transform(DeepSeekOpenAiCompatibleStreamingClient::splitLines);

        Sinks.One<Throwable> cancellationSignal = Sinks.one();

        Disposable cancellationWatcher = Flux.interval(
                        java.time.Duration.ofMillis(100)
                )
                .filter(ignored -> cancellationToken.isCancelled())
                .next()
                .subscribe(ignored -> cancellationSignal.tryEmitValue(
                        new CancellationException(
                                cancellationToken.reason()
                        )
                ));

        try {
            lines.takeUntilOther(
                            cancellationSignal.asMono()
                                    .flatMap(Mono::error)
                    )
                    .doOnNext(line -> {
                        cancellationToken.throwIfCancelled();

                        DeepSeekStreamProtocolDecoder.DecodedLine decoded =
                                decoder.decode(line);

                        if (decoded.ignored()) {
                            return;
                        }
                        if (decoded.done()) {
                            return;
                        }

                        DeepSeekStreamChunk chunk = decoded.chunk();
                        if (chunk == null) {
                            return;
                        }

                        if (chunk.promptTokens() != null) {
                            promptTokens.set(chunk.promptTokens());
                        }
                        if (chunk.completionTokens() != null) {
                            completionTokens.set(
                                    chunk.completionTokens()
                            );
                        }
                        if (StringUtils.hasText(chunk.finishReason())) {
                            finishReason.set(chunk.finishReason());
                        }

                        chunkConsumer.accept(chunk);
                    })
                    .blockLast();

            meterRegistry.counter(
                    "campus_ai_ops_model_stream_success_total"
            ).increment();

            return new DeepSeekStreamUsage(
                    promptTokens.get(),
                    completionTokens.get(),
                    finishReason.get()
            );
        } catch (CancellationException exception) {
            meterRegistry.counter(
                    "campus_ai_ops_model_stream_cancel_total"
            ).increment();
            throw exception;
        } catch (Exception exception) {
            meterRegistry.counter(
                    "campus_ai_ops_model_stream_fail_total"
            ).increment();
            throw exception;
        } finally {
            cancellationWatcher.dispose();
            meterRegistry.timer(
                    "campus_ai_ops_model_stream_duration"
            ).record(
                    System.nanoTime() - started,
                    java.util.concurrent.TimeUnit.NANOSECONDS
            );
        }
    }

    private static Flux<String> splitLines(Flux<String> chunks) {
        return Flux.create(sink -> {
            StringBuilder pending = new StringBuilder();

            chunks.subscribe(
                    chunk -> {
                        pending.append(chunk);
                        int index;
                        while ((index = indexOfLineBreak(pending)) >= 0) {
                            String line = pending.substring(0, index);
                            int consume = lineBreakLength(pending, index);
                            pending.delete(0, index + consume);
                            sink.next(line);
                        }
                    },
                    sink::error,
                    () -> {
                        if (!pending.isEmpty()) {
                            sink.next(pending.toString());
                        }
                        sink.complete();
                    }
            );
        });
    }

    private static int indexOfLineBreak(StringBuilder value) {
        for (int index = 0; index < value.length(); index++) {
            char ch = value.charAt(index);
            if (ch == '\n' || ch == '\r') {
                return index;
            }
        }
        return -1;
    }

    private static int lineBreakLength(
            StringBuilder value,
            int index
    ) {
        if (value.charAt(index) == '\r'
                && index + 1 < value.length()
                && value.charAt(index + 1) == '\n') {
            return 2;
        }
        return 1;
    }

    private Map<String, Object> buildBody(
            DeepSeekStreamRequest request
    ) {
        List<Map<String, String>> messages =
                request.messages().stream()
                        .map(item -> Map.of(
                                "role", item.role(),
                                "content", item.content()
                        ))
                        .toList();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", request.model());
        body.put("messages", messages);
        body.put("stream", true);
        body.put("stream_options",
                Map.of("include_usage", true));

        if (request.temperature() != null) {
            body.put("temperature", request.temperature());
        }
        if (request.maxTokens() != null) {
            body.put("max_tokens", request.maxTokens());
        }
        return body;
    }

    private void validate(DeepSeekStreamRequest request) {
        if (request == null
                || !StringUtils.hasText(request.endpoint())
                || !StringUtils.hasText(request.apiKey())
                || !StringUtils.hasText(request.model())
                || request.messages() == null
                || request.messages().isEmpty()) {
            throw new IllegalArgumentException(
                    "invalid model stream request"
            );
        }
    }

    private String safe(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        String normalized = value
                .replaceAll("[\\r\\n\\t]+", " ")
                .trim();
        return normalized.length() <= 500
                ? normalized
                : normalized.substring(0, 500);
    }
}
