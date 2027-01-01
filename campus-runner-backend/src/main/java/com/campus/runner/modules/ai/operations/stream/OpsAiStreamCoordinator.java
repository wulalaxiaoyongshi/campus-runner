package com.campus.runner.modules.ai.operations.stream;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;

/**
 * SSE 生命周期协调器。
 */
@Component
public class OpsAiStreamCoordinator {

    private final OpsAiStreamProperties properties;

    private final OpsAiStreamRegistry registry;

    private final TaskExecutor streamExecutor;

    private final TaskScheduler heartbeatScheduler;

    private final MeterRegistry meterRegistry;

    public OpsAiStreamCoordinator(
            OpsAiStreamProperties properties,
            OpsAiStreamRegistry registry,
            @Qualifier("opsAiStreamExecutor") TaskExecutor streamExecutor,
            @Qualifier("opsAiHeartbeatScheduler") TaskScheduler heartbeatScheduler,
            MeterRegistry meterRegistry
    ) {
        this.properties = properties;
        this.registry = registry;
        this.streamExecutor = streamExecutor;
        this.heartbeatScheduler = heartbeatScheduler;
        this.meterRegistry = meterRegistry;
    }

    public SseEmitter start(
            String streamKey,
            OpsAiStreamTask task
    ) {
        long timeoutMillis = Duration.ofSeconds(
                properties.getTimeoutSeconds()
        ).toMillis();

        SseEmitter emitter = new SseEmitter(timeoutMillis);
        OpsAiCancellationToken token = new OpsAiCancellationToken();
        OpsAiStreamHandle handle =
                new OpsAiStreamHandle(streamKey, emitter, token);

        if (!registry.register(handle)) {
            throw new IllegalStateException(
                    "same stream request is already connected"
            );
        }

        SseEmitterOpsAiStreamPublisher publisher =
                new SseEmitterOpsAiStreamPublisher(handle);

        registerCallbacks(handle);
        scheduleHeartbeat(handle, publisher);

        try {
            streamExecutor.execute(() ->
                    executeTask(handle, publisher, task)
            );
        } catch (RejectedExecutionException exception) {
            finishWithError(
                    handle,
                    publisher,
                    "STREAM_BUSY",
                    "运营AI流式任务繁忙，请稍后重试"
            );
        }

        meterRegistry.counter(
                "campus_ai_ops_stream_open_total"
        ).increment();

        return emitter;
    }

    private void executeTask(
            OpsAiStreamHandle handle,
            SseEmitterOpsAiStreamPublisher publisher,
            OpsAiStreamTask task
    ) {
        long started = System.nanoTime();

        try {
            task.execute(
                    publisher,
                    handle.getCancellationToken()
            );

            if (!handle.getCancellationToken().isCancelled()
                    && handle.markTerminal()) {
                handle.cancelHeartbeat();
                handle.getEmitter().complete();
                meterRegistry.counter(
                        "campus_ai_ops_stream_success_total"
                ).increment();
            }
        } catch (OpsAiStreamDisconnectedException exception) {
            handle.getCancellationToken().cancel("client disconnected");
            meterRegistry.counter(
                    "campus_ai_ops_stream_disconnect_total"
            ).increment();
        } catch (Exception exception) {
            if (!handle.getCancellationToken().isCancelled()) {
                finishWithError(
                        handle,
                        publisher,
                        "STREAM_EXECUTE_FAILED",
                        exception.getMessage()
                );
            }
        } finally {
            cleanup(handle);
            meterRegistry.timer(
                    "campus_ai_ops_stream_duration"
            ).record(System.nanoTime() - started,
                    java.util.concurrent.TimeUnit.NANOSECONDS);
        }
    }

    private void registerCallbacks(OpsAiStreamHandle handle) {
        handle.getEmitter().onCompletion(() -> {
            handle.getCancellationToken().cancel("stream completed");
            cleanup(handle);
        });

        handle.getEmitter().onTimeout(() -> {
            handle.getCancellationToken().cancel("stream timeout");
            if (handle.markTerminal()) {
                handle.getEmitter().complete();
            }
            meterRegistry.counter(
                    "campus_ai_ops_stream_timeout_total"
            ).increment();
            cleanup(handle);
        });

        handle.getEmitter().onError(error -> {
            handle.getCancellationToken().cancel("stream transport error");
            meterRegistry.counter(
                    "campus_ai_ops_stream_transport_error_total"
            ).increment();
            cleanup(handle);
        });
    }

    private void scheduleHeartbeat(
            OpsAiStreamHandle handle,
            SseEmitterOpsAiStreamPublisher publisher
    ) {
        Duration interval = Duration.ofSeconds(
                Math.max(5, properties.getHeartbeatSeconds())
        );

        ScheduledFuture<?> future =
                heartbeatScheduler.scheduleAtFixedRate(
                        publisher::heartbeat,
                        Instant.now().plus(interval),
                        interval
                );
        handle.setHeartbeatFuture(future);
    }

    private void finishWithError(
            OpsAiStreamHandle handle,
            SseEmitterOpsAiStreamPublisher publisher,
            String code,
            String message
    ) {
        if (!handle.markTerminal()) {
            return;
        }

        try {
            publisher.error(code, message);
        } catch (Exception ignored) {
            // 客户端已经断开时不再二次抛出。
        } finally {
            handle.cancelHeartbeat();
            handle.getEmitter().complete();
            meterRegistry.counter(
                    "campus_ai_ops_stream_fail_total",
                    "code", code
            ).increment();
            cleanup(handle);
        }
    }

    private void cleanup(OpsAiStreamHandle handle) {
        handle.cancelHeartbeat();
        registry.remove(handle.getStreamKey(), handle);
    }
}
