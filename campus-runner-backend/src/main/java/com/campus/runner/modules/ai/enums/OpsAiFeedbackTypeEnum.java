package com.campus.runner.modules.ai.enums;

import java.util.Locale;

public enum OpsAiFeedbackTypeEnum {

    HELPFUL,
    NOT_HELPFUL,
    INCORRECT_DATA,
    WRONG_INTERPRETATION;

    public static boolean isValid(String value) {
        return normalize(value) != null;
    }

    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (OpsAiFeedbackTypeEnum item : values()) {
            if (item.name().equals(normalized)) {
                return item.name();
            }
        }
        return null;
    }
}
