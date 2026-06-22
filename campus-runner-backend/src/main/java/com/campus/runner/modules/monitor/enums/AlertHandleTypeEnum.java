package com.campus.runner.modules.monitor.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 业务告警处理类型枚举。
 */
@Getter
@AllArgsConstructor
public enum AlertHandleTypeEnum {

    ACKNOWLEDGE(1, "确认"),
    RESOLVE(2, "解决"),
    IGNORE(3, "忽略"),
    REOPEN(4, "重新打开");

    private final Integer code;
    private final String desc;

    public static String getDesc(Integer code) {
        if (code == null) {
            return "";
        }

        for (AlertHandleTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}