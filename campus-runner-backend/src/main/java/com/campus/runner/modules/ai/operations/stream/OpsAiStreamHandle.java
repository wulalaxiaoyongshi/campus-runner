package com.campus.runner.modules.ai.operations.stream;

import lombok.Getter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;

@Getter
public final class OpsAiStreamHandle {

    private final String streamKey;

    private final SseEmitter emitter;

    private final OpsAiCancellationToken cancellationToken;

    private final Instant createdAt;

    private final AtomicBoolean terminal = new AtomicBoolean(false);

    private volatile ScheduledFuture<?> heartbeatFuture;

    public OpsAiStreamHandle(
            String streamKey,
            SseEmitter emitter,
            OpsAiCancellationToken cancellationToken
    ) {
        this.streamKey = streamKey;
        this.emitter = emitter;
        this.cancellationToken = cancellationToken;
        this.createdAt = Instant.now();
    }

    public boolean markTerminal() {
        return terminal.compareAndSet(false, true);
    }

    public void setHeartbeatFuture(ScheduledFuture<?> heartbeatFuture) {
        this.heartbeatFuture = heartbeatFuture;
    }

    public void cancelHeartbeat() {
        ScheduledFuture<?> future = heartbeatFuture;
        if (future != null) {
            future.cancel(false);
        }
    }
}
