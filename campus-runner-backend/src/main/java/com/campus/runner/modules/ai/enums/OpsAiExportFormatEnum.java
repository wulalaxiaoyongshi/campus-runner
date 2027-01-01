package com.campus.runner.modules.ai.enums;

import java.util.Locale;

public enum OpsAiExportFormatEnum {

    CSV,
    XLSX,
    PDF;

    public static boolean isValid(String value) {
        return normalize(value) != null;
    }

    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (OpsAiExportFormatEnum item : values()) {
            if (item.name().equals(normalized)) {
                return item.name();
            }
        }
        return null;
    }
}
