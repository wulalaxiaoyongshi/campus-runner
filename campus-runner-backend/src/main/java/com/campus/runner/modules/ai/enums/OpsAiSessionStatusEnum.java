package com.campus.runner.modules.ai.enums;

import java.util.Locale;

public enum OpsAiSessionStatusEnum {

    ACTIVE(1, "ACTIVE"),
    CLOSED(2, "CLOSED"),
    ARCHIVED(3, "CLOSED");

    private final Integer dbCode;
    private final String apiCode;

    OpsAiSessionStatusEnum(Integer dbCode, String apiCode) {
        this.dbCode = dbCode;
        this.apiCode = apiCode;
    }

    public Integer getDbCode() {
        return dbCode;
    }

    public String getApiCode() {
        return apiCode;
    }

    public static Integer fromApiCode(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ACTIVE" -> ACTIVE.dbCode;
            case "CLOSED" -> CLOSED.dbCode;
            default -> null;
        };
    }

    public static String toApiCode(Integer value) {
        if (value == null) {
            return null;
        }
        for (OpsAiSessionStatusEnum item : values()) {
            if (item.dbCode.equals(value)) {
                return item.apiCode;
            }
        }
        return null;
    }

    public static boolean isActive(Integer value) {
        return ACTIVE.dbCode.equals(value);
    }
}
