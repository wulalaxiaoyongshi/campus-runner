package com.campus.runner.modules.ocr.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * OCR 关联业务类型枚举。
 */
@Getter
@AllArgsConstructor
public enum OcrBusinessTypeEnum {

    RUNNER_APPLICATION("RUNNER_APPLICATION", "跑腿员申请"),
    ORDER_PICKUP("ORDER_PICKUP", "订单取件"),
    ORDER_DELIVERY("ORDER_DELIVERY", "订单送达"),
    COMPLAINT("COMPLAINT", "投诉证据"),
    OTHER("OTHER", "其他");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return Arrays.stream(values())
                .anyMatch(item -> item.code.equals(code));
    }

    public static String getDesc(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .map(OcrBusinessTypeEnum::getDesc)
                .findFirst()
                .orElse("未知业务类型");
    }
}