package com.campus.runner.modules.eta.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 * ETA 启用状态枚举。
 */
@Getter
public enum EtaEnabledStatusEnum {

    /**
     * 禁用。
     */
    DISABLED(0, "禁用"),

    /**
     * 启用。
     */
    ENABLED(1, "启用");

    private final Integer code;

    private final String desc;

    EtaEnabledStatusEnum(
            Integer code,
            String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static boolean isValid(Integer code) {
        return Arrays.stream(values())
                .anyMatch(item -> item.code.equals(code));
    }

    public static String getDescByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (EtaEnabledStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return null;
    }
}