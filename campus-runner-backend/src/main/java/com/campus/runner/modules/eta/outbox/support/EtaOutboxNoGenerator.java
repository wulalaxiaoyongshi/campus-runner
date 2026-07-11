package com.campus.runner.modules.eta.outbox.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * ETA Outbox 事件编号生成器。
 */
public final class EtaOutboxNoGenerator {

    private EtaOutboxNoGenerator() {
    }

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    /**
     * 生成事件编号。
     *
     * 示例：
     * ETOBX20260703123015999123456
     */
    public static String eventNo() {
        return "ETOBX"
                + LocalDateTime.now().format(FORMATTER)
                + randomSixDigits();
    }

    private static String randomSixDigits() {
        int number =
                ThreadLocalRandom.current()
                        .nextInt(100000, 1000000);

        return String.valueOf(number);
    }
}