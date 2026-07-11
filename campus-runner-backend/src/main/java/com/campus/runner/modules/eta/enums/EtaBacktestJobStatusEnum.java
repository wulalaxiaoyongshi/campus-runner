package com.campus.runner.modules.eta.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 * ETA 回测任务状态枚举。
 */
@Getter
public enum EtaBacktestJobStatusEnum {

    /**
     * 待执行。
     */
    PENDING(0, "待执行"),

    /**
     * 执行中。
     */
    RUNNING(1, "执行中"),

    /**
     * 成功。
     */
    SUCCESS(2, "成功"),

    /**
     * 失败。
     */
    FAILED(3, "失败");

    private final Integer code;

    private final String desc;

    EtaBacktestJobStatusEnum(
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

        for (EtaBacktestJobStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return null;
    }
}