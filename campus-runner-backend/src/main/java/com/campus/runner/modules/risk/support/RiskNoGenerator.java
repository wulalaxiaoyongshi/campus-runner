package com.campus.runner.modules.risk.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * P09 风控模块编号生成器。
 *
 * 第一版使用：
 * 前缀 + 年月日时分秒毫秒 + 6位随机数
 *
 * 后续如果你项目统一接入雪花算法，
 * 可以把这里替换成 SnowflakeIdGenerator。
 */
public final class RiskNoGenerator {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private RiskNoGenerator() {
    }

    public static String blacklistNo() {
        return build("RBL");
    }

    public static String ruleBizNo() {
        return build("RRU");
    }

    public static String eventNo() {
        return build("REV");
    }

    public static String caseNo() {
        return build("RCA");
    }

    public static String appealNo() {
        return build("RAP");
    }

    public static String deviceContextNo() {
        return build("RDC");
    }

    public static String outboxEventKey(
            String bizType,
            Long bizId) {

        return "RISK:"
                + bizType
                + ":"
                + bizId;
    }

    private static String build(String prefix) {
        return prefix
                + LocalDateTime.now().format(FORMATTER)
                + randomSixDigits();
    }

    private static String randomSixDigits() {
        int value =
                ThreadLocalRandom
                        .current()
                        .nextInt(0, 1_000_000);

        return String.format("%06d", value);
    }
}