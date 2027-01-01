package com.campus.runner.modules.ai.operations.support;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public final class OpsAiNoGenerator {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private OpsAiNoGenerator() {
    }

    public static String queryNo(Clock clock) {
        return build("AOQ", clock);
    }

    public static String exportJobNo(Clock clock) {
        return build("AOE", clock);
    }

    private static String build(String prefix, Clock clock) {
        return prefix
                + LocalDateTime.now(clock).format(FORMATTER)
                + UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 10)
                .toUpperCase();
    }
}
