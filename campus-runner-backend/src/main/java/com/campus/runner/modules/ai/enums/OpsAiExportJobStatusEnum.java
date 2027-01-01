package com.campus.runner.modules.ai.enums;

import java.util.Locale;

public enum OpsAiExportJobStatusEnum {

    PENDING,
    PROCESSING,
    SUCCESS,
    FAILED,
    CANCELLED;

    public String getCode() {
        return name();
    }

    public static OpsAiExportJobStatusEnum fromCode(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (OpsAiExportJobStatusEnum item : values()) {
            if (item.name().equals(normalized)) {
                return item;
            }
        }
        return null;
    }
}
