package com.campus.runner.modules.eta.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 * ETA 预测触发类型枚举。
 */
@Getter
public enum EtaTriggerTypeEnum {

    /**
     * 下单前估算。
     */
    PRE_ORDER("PRE_ORDER", "下单前估算"),

    /**
     * 订单创建后。
     */
    ORDER_CREATED("ORDER_CREATED", "订单创建"),

    /**
     * 跑腿员接单后。
     */
    ORDER_ACCEPTED("ORDER_ACCEPTED", "跑腿员接单"),

    /**
     * 跑腿员已取件。
     */
    PICKED_UP("PICKED_UP", "已取件"),

    /**
     * 跑腿员位置变化。
     */
    LOCATION_UPDATED("LOCATION_UPDATED", "位置变化"),

    /**
     * 管理员手动触发。
     */
    MANUAL("MANUAL", "手动触发");

    private final String code;

    private final String desc;

    EtaTriggerTypeEnum(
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

        for (EtaTriggerTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return null;
    }
}