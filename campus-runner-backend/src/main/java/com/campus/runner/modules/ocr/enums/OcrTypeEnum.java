package com.campus.runner.modules.ocr.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * OCR 类型枚举。
 */
@Getter
@AllArgsConstructor
public enum OcrTypeEnum {

    STUDENT_CARD("STUDENT_CARD", "学生证识别"),
    PICKUP_CODE("PICKUP_CODE", "取件码识别"),
    EXPRESS_WAYBILL("EXPRESS_WAYBILL", "快递面单识别"),
    DELIVERY_PROOF("DELIVERY_PROOF", "送达凭证识别"),
    GENERAL_TEXT("GENERAL_TEXT", "通用文字识别");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return Arrays.stream(values())
                .anyMatch(item -> item.code.equals(code));
    }

    public static String getDesc(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .map(OcrTypeEnum::getDesc)
                .findFirst()
                .orElse("未知类型");
    }
}