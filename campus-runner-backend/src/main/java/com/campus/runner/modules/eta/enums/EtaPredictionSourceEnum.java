package com.campus.runner.modules.eta.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 * ETA 预测来源枚举。
 *
 * 第一版主要用于返回给前端展示：
 * 这个 ETA 是下单前估算，还是订单中根据最新位置计算出来的。
 */
@Getter
public enum EtaPredictionSourceEnum {

    /**
     * 下单前估算。
     */
    PRE_ORDER("PRE_ORDER", "下单前估算"),

    /**
     * 订单内最新 ETA。
     */
    ORDER_LATEST("ORDER_LATEST", "订单最新ETA"),

    /**
     * 历史记录。
     */
    HISTORY("HISTORY", "ETA历史记录");

    private final String code;

    private final String desc;

    EtaPredictionSourceEnum(
            String code,
            String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static boolean isValid(String code) {
        return Arrays.stream(values())
                .anyMatch(item -> item.code.equals(code));
    }

    public static String getDescByCode(String code) {
        if (code == null) {
            return null;
        }

        for (EtaPredictionSourceEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return null;
    }
}