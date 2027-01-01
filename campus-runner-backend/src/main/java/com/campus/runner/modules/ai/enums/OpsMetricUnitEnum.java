package com.campus.runner.modules.ai.enums;

import java.util.Locale;

public enum OpsMetricUnitEnum {

    COUNT,
    AMOUNT,
    PERCENT,
    SECONDS,
    MINUTES;

    public static boolean isValid(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (OpsMetricUnitEnum item : values()) {
            if (item.name().equals(normalized)) {
                return true;
            }
        }
        return false;
    }
}
