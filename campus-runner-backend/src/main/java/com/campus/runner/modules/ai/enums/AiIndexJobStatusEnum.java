package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 知识库索引任务状态。
 */
@Getter
@AllArgsConstructor
public enum AiIndexJobStatusEnum {

    PENDING(0, "待处理"),
    PROCESSING(1, "处理中"),
    SUCCESS(2, "成功"),
    FAILED(3, "失败"),
    CANCELED(4, "已取消");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }
        for (AiIndexJobStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(Integer code) {
        for (AiIndexJobStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }

    public static boolean canStart(Integer code) {
        return PENDING.code.equals(code)
                || FAILED.code.equals(code);
    }

    public static boolean isFinished(Integer code) {
        return SUCCESS.code.equals(code)
                || FAILED.code.equals(code)
                || CANCELED.code.equals(code);
    }
}