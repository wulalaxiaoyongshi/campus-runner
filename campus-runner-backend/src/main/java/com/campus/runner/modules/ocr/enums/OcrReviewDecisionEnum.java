package com.campus.runner.modules.ocr.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * OCR 人工复核决定枚举。
 */
@Getter
@AllArgsConstructor
public enum OcrReviewDecisionEnum {

    APPROVE("APPROVE", "复核通过"),
    REJECT("REJECT", "复核驳回");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return Arrays.stream(values())
                .anyMatch(item -> item.code.equals(code));
    }

    public static String getDesc(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .map(OcrReviewDecisionEnum::getDesc)
                .findFirst()
                .orElse("未知复核决定");
    }
}