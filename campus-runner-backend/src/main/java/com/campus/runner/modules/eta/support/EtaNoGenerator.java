package com.campus.runner.modules.eta.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * ETA 模块业务编号生成器。
 *
 * 作用：
 * 1. 生成 ETA 预测编号 predictionNo。
 * 2. 生成 ETA 回测任务编号 jobNo。
 *
 * 注意：
 * 编号只是方便业务展示和排查问题；
 * 真正防重复还是靠数据库唯一索引。
 */
public final class EtaNoGenerator {

    private EtaNoGenerator() {
    }

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    /**
     * 生成 ETA 预测编号。
     *
     * 示例：
     * ETA20260703123015999123456
     */
    public static String predictionNo() {
        return "ETA"
                + LocalDateTime.now().format(FORMATTER)
                + randomSixDigits();
    }

    /**
     * 生成 ETA 回测任务编号。
     *
     * 示例：
     * ETABT20260703123015999123456
     */
    public static String backtestJobNo() {
        return "ETABT"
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