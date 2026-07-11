package com.campus.runner.modules.eta.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 * ETA 模型模式枚举。
 */
@Getter
public enum EtaModelModeEnum {

    /**
     * 规则版。
     */
    RULE("RULE", "规则版"),

    /**
     * 机器学习模型。
     */
    ML_MODEL("ML_MODEL", "机器学习模型"),

    /**
     * 规则 + 模型混合。
     */
    HYBRID("HYBRID", "混合模式");

    private final String code;

    private final String desc;

    EtaModelModeEnum(
            String code,
            String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static boolean isValid(String code) {
        return Arrays.stream(values())
                .anyMatch(item -> item.code.equals(code));
    }

    public static String getDescByCode(String code) {
        if (code == null) {
            return null;
        }

        for (EtaModelModeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return null;
    }
}