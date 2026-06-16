package com.campus.runner.modules.order.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 订单相关业务编号生成器。
 *
 * 说明：
 * 1. 第一版使用时间戳 + 随机数。
 * 2. 生产高并发下后续可替换为雪花算法、Redis 发号器或数据库号段模式。
 */
public final class OrderNoGenerator {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private OrderNoGenerator() {
    }

    public static String orderNo() {
        return "O" + timePart() + randomPart();
    }

    public static String payNo() {
        return "P" + timePart() + randomPart();
    }

    public static String outTradeNo(String orderNo) {
        return "OT" + orderNo;
    }

    public static String refundNo() {
        return "R" + timePart() + randomPart();
    }

    public static String outRefundNo(String orderNo) {
        return "OR" + orderNo;
    }

    public static String cancelNo() {
        return "C" + timePart() + randomPart();
    }

    public static String walletNo() {
        return "W" + timePart() + randomPart();
    }

    public static String walletFlowNo() {
        return "WF" + timePart() + randomPart();
    }

    public static String platformIncomeNo() {
        return "PI" + timePart() + randomPart();
    }

    private static String timePart() {
        return LocalDateTime.now().format(FORMATTER);
    }

    private static String randomPart() {
        return String.valueOf(ThreadLocalRandom.current().nextInt(100000, 999999));
    }

    /**
     * 生成投诉编号。
     *
     * 示例：
     * CP20260616153025123A1B2C3D4E5
     *
     * 时间 + UUID 随机段，支持多实例部署。
     * 数据库 uk_complaint_no 作为最终唯一性兜底。
     */
    public static String complaintNo() {
        String timePart =
                LocalDateTime.now()
                        .format(FORMATTER);

        String randomPart =
                UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 10)
                        .toUpperCase(Locale.ROOT);

        return "CP" + timePart + randomPart;
    }
}