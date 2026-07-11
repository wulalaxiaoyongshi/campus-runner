package com.campus.runner.modules.dispatch.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 智能派单模块编号生成器。
 */
public final class DispatchNoGenerator {

    private DispatchNoGenerator() {
    }

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    public static String taskNo() {
        return "DSPT"
                + LocalDateTime.now().format(FORMATTER)
                + randomSixDigits();
    }

    public static String recommendationNo() {
        return "DSPR"
                + LocalDateTime.now().format(FORMATTER)
                + randomSixDigits();
    }

    public static String feedbackNo() {
        return "DSPF"
                + LocalDateTime.now().format(FORMATTER)
                + randomSixDigits();
    }

    public static String outboxEventNo() {
        return "DSPO"
                + LocalDateTime.now().format(FORMATTER)
                + randomSixDigits();
    }

    private static String randomSixDigits() {
        int value =
                ThreadLocalRandom.current()
                        .nextInt(100000, 1000000);

        return String.valueOf(value);
    }
}