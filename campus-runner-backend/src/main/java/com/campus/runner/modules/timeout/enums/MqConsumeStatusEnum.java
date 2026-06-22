package com.campus.runner.modules.timeout.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * MQ 消费状态枚举。
 */
@Getter
@AllArgsConstructor
public enum MqConsumeStatusEnum {

    PROCESSING(0, "处理中"),
    SUCCESS(1, "成功"),
    FAILED(2, "失败");

    private final Integer code;
    private final String desc;

    public static String getDesc(Integer code) {
        if (code == null) {
            return "";
        }

        for (MqConsumeStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}