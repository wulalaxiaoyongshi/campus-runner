package com.campus.runner.modules.ai.enums;

import java.util.Locale;

public enum OpsAiPreferredChartTypeEnum {

    AUTO,
    TABLE,
    LINE,
    BAR,
    PIE,
    NONE;

    public static boolean isValid(String value) {
        return normalize(value) != null;
    }

    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return AUTO.name();
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (OpsAiPreferredChartTypeEnum item : values()) {
            if (item.name().equals(normalized)) {
                return item.name();
            }
        }
        return null;
    }
}
