package com.campus.runner.modules.timeout.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单超时任务状态枚举。
 *
 * 状态流转：
 * WAITING -> PROCESSING -> SUCCESS
 * WAITING -> PROCESSING -> FAILED
 * FAILED -> WAITING
 * FAILED -> DEAD_LETTER
 * WAITING / FAILED -> CANCELLED
 * WAITING / PROCESSING -> SKIPPED
 */
@Getter
@AllArgsConstructor
public enum OrderTimeoutTaskStatusEnum {

    WAITING(0, "待处理"),
    PROCESSING(1, "处理中"),
    SUCCESS(2, "成功"),
    FAILED(3, "失败"),
    DEAD_LETTER(4, "死信"),
    CANCELLED(5, "已取消"),
    SKIPPED(6, "已跳过");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (OrderTimeoutTaskStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }

    public static String getDesc(Integer code) {
        if (code == null) {
            return "";
        }

        for (OrderTimeoutTaskStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }

    public static boolean canRetry(Integer code) {
        return FAILED.code.equals(code)
                || DEAD_LETTER.code.equals(code);
    }

    public static boolean canCancel(Integer code) {
        return WAITING.code.equals(code)
                || FAILED.code.equals(code);
    }

    public static boolean isFinished(Integer code) {
        return SUCCESS.code.equals(code)
                || DEAD_LETTER.code.equals(code)
                || CANCELLED.code.equals(code)
                || SKIPPED.code.equals(code);
    }
}