package com.campus.runner.testing;

import com.campus.runner.modules.timeout.mq.DelayMessageSendResult;
import java.time.LocalDateTime;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

// Records the simulated recipient outside the publisher's MySQL transaction.
class OutboxSendRecorder extends TimeoutPublisherHarness {
    interface Boundary {
        default void entering() {}
        default void received() {}
        default String sendStatus() { return "SEND_OK"; }
        default DelayMessageSendResult reply(DelayMessageSendResult result) { return result; }
    }

    private final ThreadLocal<Boundary> active = new ThreadLocal<>();
    private final ConcurrentMap<String, AtomicInteger> attempts = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, AtomicInteger> receipts = new ConcurrentHashMap<>();

    void during(Boundary boundary, Runnable action) {
        active.set(boundary);
        try { action.run(); } finally { active.remove(); }
    }
    int attempts(String key) { return attempts.getOrDefault(key, new AtomicInteger()).get(); }
    int receipts(String key) { return receipts.getOrDefault(key, new AtomicInteger()).get(); }

    @Override public DelayMessageSendResult sendDeliverTimeMessage(
            String topic, String tag, String key, String body, LocalDateTime deadline) {
        int attempt = attempts.computeIfAbsent(key, ignored -> new AtomicInteger()).incrementAndGet();
        System.out.printf("OB_ATTEMPT key=%s number=%d%n", key, attempt);
        var boundary = active.get();
        if (boundary != null) boundary.entering();
        var receipt = super.sendDeliverTimeMessage(topic, tag, key, body, deadline);
        receipts.computeIfAbsent(key, ignored -> new AtomicInteger()).incrementAndGet();
        System.out.printf("OB_RECEIPT key=%s attempt=%d simulatedId=%s%n", key, attempt, receipt.getMessageId());
        if (boundary != null) {
            receipt.setSendStatus(boundary.sendStatus());
            boundary.received();
            return boundary.reply(receipt);
        }
        return receipt;
    }
}
