package com.campus.runner.modules.ai.operations.stream;

import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 请求级取消令牌。
 *
 * <p>浏览器断开、SSE 超时、服务主动取消时，后续工具与模型调用必须定期检查。</p>
 */
public final class OpsAiCancellationToken {

    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    private volatile String reason;

    public boolean cancel(String cancelReason) {
        boolean changed = cancelled.compareAndSet(false, true);
        if (changed) {
            reason = cancelReason;
        }
        return changed;
    }

    public boolean isCancelled() {
        return cancelled.get();
    }

    public String reason() {
        return reason;
    }

    public void throwIfCancelled() {
        if (isCancelled()) {
            throw new CancellationException(
                    reason == null ? "stream cancelled" : reason
            );
        }
    }
}
