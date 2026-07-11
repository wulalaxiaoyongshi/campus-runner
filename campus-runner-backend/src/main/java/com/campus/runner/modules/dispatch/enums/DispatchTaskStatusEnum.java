package com.campus.runner.modules.dispatch.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 派单任务状态枚举。
 */
@Getter
@AllArgsConstructor
public enum DispatchTaskStatusEnum {

    PENDING(0, "待执行"),
    RUNNING(1, "执行中"),
    SUCCESS(2, "成功"),
    FAILED(3, "失败"),
    CANCELLED(4, "已取消");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (DispatchTaskStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }

    public static String getDescByCode(Integer code) {
        if (code == null) {
            return "";
        }

        for (DispatchTaskStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }

    public static boolean canRetry(Integer code) {
        return FAILED.code.equals(code);
    }
}