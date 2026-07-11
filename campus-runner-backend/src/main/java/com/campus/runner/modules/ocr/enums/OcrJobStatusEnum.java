package com.campus.runner.modules.ocr.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * OCR 任务状态枚举。
 */
@Getter
@AllArgsConstructor
public enum OcrJobStatusEnum {

    PENDING("PENDING", "待处理"),
    PROCESSING("PROCESSING", "处理中"),
    SUCCESS("SUCCESS", "识别成功"),
    FAILED("FAILED", "识别失败"),
    MANUAL_REVIEW("MANUAL_REVIEW", "待人工复核"),
    REJECTED("REJECTED", "已驳回");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return Arrays.stream(values())
                .anyMatch(item -> item.code.equals(code));
    }

    public static String getDesc(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .map(OcrJobStatusEnum::getDesc)
                .findFirst()
                .orElse("未知状态");
    }

    public static boolean canAppRetry(String code) {
        return FAILED.code.equals(code);
    }

    public static boolean canAdminReview(String code) {
        return MANUAL_REVIEW.code.equals(code);
    }

    public static boolean canAdminReprocess(String code) {
        return FAILED.code.equals(code)
                || MANUAL_REVIEW.code.equals(code)
                || REJECTED.code.equals(code);
    }
}