package com.campus.runner.modules.ai.enums;

import java.util.Locale;

public enum OpsAiQueryStatusEnum {

    PROCESSING("PROCESSING", "处理中"),
    SUCCESS("SUCCESS", "成功"),
    FAILED("FAILED", "失败"),
    BLOCKED("BLOCKED", "已拦截");

    private final String code;
    private final String desc;

    OpsAiQueryStatusEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static boolean isValid(String value) {
        return fromCode(value) != null;
    }

    public static OpsAiQueryStatusEnum fromCode(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (OpsAiQueryStatusEnum item : values()) {
            if (item.code.equals(normalized)) {
                return item;
            }
        }
        return null;
    }

    public static String getDesc(String value) {
        OpsAiQueryStatusEnum item = fromCode(value);
        return item == null ? "未知" : item.desc;
    }
}
