package com.campus.runner.modules.order.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
}