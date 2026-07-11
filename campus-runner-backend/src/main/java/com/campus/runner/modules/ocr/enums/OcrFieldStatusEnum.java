package com.campus.runner.modules.ocr.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * OCR 字段状态枚举。
 */
@Getter
@AllArgsConstructor
public enum OcrFieldStatusEnum {

    EXTRACTED("EXTRACTED", "已提取"),
    MISSING("MISSING", "缺失"),
    AMBIGUOUS("AMBIGUOUS", "疑似不确定"),
    INVALID("INVALID", "无效"),
    CONFIRMED("CONFIRMED", "已确认");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return Arrays.stream(values())
                .anyMatch(item -> item.code.equals(code));
    }

    public static String getDesc(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .map(OcrFieldStatusEnum::getDesc)
                .findFirst()
                .orElse("未知字段状态");
    }
}