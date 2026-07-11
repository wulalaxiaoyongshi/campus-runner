package com.campus.runner.modules.dispatch.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 派单模型模式枚举。
 */
@Getter
@AllArgsConstructor
public enum DispatchModelModeEnum {

    RULE("RULE", "规则模型"),
    HYBRID("HYBRID", "混合模型"),
    ML_MODEL("ML_MODEL", "机器学习模型");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }

        for (DispatchModelModeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }

    public static String getDescByCode(String code) {
        if (code == null || code.isBlank()) {
            return "";
        }

        for (DispatchModelModeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}