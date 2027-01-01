package com.campus.runner.modules.ai.enums;

import java.util.Arrays;

public enum AiComplaintFeedbackTypeEnum {
    ACCURATE,
    PARTIALLY_ACCURATE,
    INACCURATE,
    UNSAFE;

    public static boolean isValid(String value) {
        return value != null && Arrays.stream(values()).anyMatch(item -> item.name().equals(value));
    }
}
