package com.campus.runner.modules.ai.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * P13 AI 客服编号生成器。
 *
 * 说明：
 * 1. 只负责业务展示编号，不承担分布式主键职责。
 * 2. 数据库主键仍由自增 ID 或项目已有 ID 策略负责。
 */
public final class AiCustomerServiceNoGenerator {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private AiCustomerServiceNoGenerator() {
    }

    public static String sessionNo() {
        return build("AIS");
    }

    public static String messageNo() {
        return build("AIM");
    }

    public static String handoffNo() {
        return build("AIH");
    }

    public static String unansweredNo() {
        return build("AIU");
    }

    private static String build(String prefix) {
        return prefix
                + LocalDateTime.now().format(FORMATTER)
                + ThreadLocalRandom.current().nextInt(1000, 9999);
    }
}
