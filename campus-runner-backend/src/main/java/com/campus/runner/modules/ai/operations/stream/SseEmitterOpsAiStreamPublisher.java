package com.campus.runner.modules.ai.operations.stream;

import com.campus.runner.modules.ai.enums.OpsAiSseEventTypeEnum;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 对 SseEmitter 的线程安全封装。
 *
 * <p>SseEmitter 本身允许异步发送，但多个线程并发写入时仍应串行化事件顺序。</p>
 */
public class SseEmitterOpsAiStreamPublisher
        implements OpsAiStreamEventPublisher {

    private final OpsAiStreamHandle handle;

    private final ReentrantLock sendLock = new ReentrantLock();

    public SseEmitterOpsAiStreamPublisher(OpsAiStreamHandle handle) {
        this.handle = handle;
    }

    @Override
    public void plan(Object data) {
        send(OpsAiSseEventTypeEnum.PLAN.getEventName(), data);
    }

    @Override
    public void toolCall(Object data) {
        send(OpsAiSseEventTypeEnum.TOOL_CALL.getEventName(), data);
    }

    @Override
    public void data(Object data) {
        send(OpsAiSseEventTypeEnum.DATA.getEventName(), data);
    }

    @Override
    public void analysisDelta(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        send(
                OpsAiSseEventTypeEnum.ANALYSIS_DELTA.getEventName(),
                Map.of("text", text)
        );
    }

    @Override
    public void chart(Object data) {
        send(OpsAiSseEventTypeEnum.CHART.getEventName(), data);
    }

    @Override
    public void done(Object data) {
        send(OpsAiSseEventTypeEnum.DONE.getEventName(), data);
    }

    @Override
    public boolean isCancelled() {
        return handle.getCancellationToken().isCancelled();
    }

    @Override
    public void throwIfCancelled() {
        handle.getCancellationToken().throwIfCancelled();
    }

    public void error(String code, String message) {
        send(
                OpsAiSseEventTypeEnum.ERROR.getEventName(),
                Map.of(
                        "code", code == null ? "STREAM_ERROR" : code,
                        "message", safeMessage(message)
                )
        );
    }

    public void heartbeat() {
        if (isCancelled() || handle.getTerminal().get()) {
            return;
        }
        sendLock.lock();
        try {
            handle.getEmitter().send(
                    SseEmitter.event().comment("heartbeat")
            );
        } catch (IOException | IllegalStateException exception) {
            handle.getCancellationToken().cancel("heartbeat send failed");
        } finally {
            sendLock.unlock();
        }
    }

    private void send(String eventName, Object data) {
        throwIfCancelled();

        sendLock.lock();
        try {
            throwIfCancelled();
            handle.getEmitter().send(
                    SseEmitter.event()
                            .name(eventName)
                            .data(data == null ? Map.of() : data)
            );
        } catch (IOException | IllegalStateException exception) {
            handle.getCancellationToken().cancel("client disconnected");
            throw new OpsAiStreamDisconnectedException(
                    "SSE client disconnected",
                    exception
            );
        } finally {
            sendLock.unlock();
        }
    }

    private String safeMessage(String value) {
        if (value == null || value.isBlank()) {
            return "stream execution failed";
        }
        String normalized = value.replaceAll("[\\r\\n\\t]+", " ").trim();
        return normalized.length() <= 300
                ? normalized
                : normalized.substring(0, 300);
    }
}
