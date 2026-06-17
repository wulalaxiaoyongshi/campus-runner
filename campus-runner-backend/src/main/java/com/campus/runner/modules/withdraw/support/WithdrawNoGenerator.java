package com.campus.runner.modules.withdraw.support;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/**
 * 提现模块业务编号生成器。
 *
 * 数据库唯一索引仍然是最终防线。
 */
public final class WithdrawNoGenerator {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern(
                    "yyyyMMddHHmmssSSS",
                    Locale.ROOT
            );

    private WithdrawNoGenerator() {
    }

    /**
     * 提现单号。
     */
    public static String withdrawNo() {
        return "W"
                + LocalDateTime.now().format(FORMATTER)
                + randomPart();
    }

    /**
     * 钱包流水号。
     */
    public static String walletFlowNo() {
        return "WF"
                + LocalDateTime.now().format(FORMATTER)
                + randomPart();
    }

    /**
     * 平台内部转账单号。
     */
    public static String transferNo() {
        return "WT"
                + LocalDateTime.now().format(FORMATTER)
                + randomPart();
    }

    private static String randomPart() {
        return UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12)
                .toUpperCase(Locale.ROOT);
    }
}