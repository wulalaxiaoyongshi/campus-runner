package com.campus.runner.modules.pricing.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 定价模块业务编号生成器。
 *
 * 作用：
 * 1. 生成报价编号 quoteNo。
 * 2. 生成规则版本快照 ruleVersion。
 *
 * 注意：
 * 1. 真正防重复靠数据库唯一索引。
 * 2. 这里生成的是业务编号，方便前端展示和排查问题。
 */
public final class PricingNoGenerator {

    private PricingNoGenerator() {
    }

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    /**
     * 生成报价编号。
     *
     * 示例：
     * PQ20260701103015999123456
     */
    public static String quoteNo() {
        return "PQ"
                + LocalDateTime.now().format(DATE_TIME_FORMATTER)
                + randomSixDigits();
    }

    /**
     * 生成定价规则版本快照。
     *
     * 示例：
     * PV20260701103015999123456
     *
     * 业务含义：
     * 每次创建报价时，都保存当前使用的定价版本。
     * 后续后台改规则，不影响已经生成的报价和订单。
     */
    public static String pricingVersion() {
        return "PV"
                + LocalDateTime.now().format(DATE_TIME_FORMATTER)
                + randomSixDigits();
    }

    private static String randomSixDigits() {
        int number =
                ThreadLocalRandom.current()
                        .nextInt(100000, 1000000);

        return String.valueOf(number);
    }
}