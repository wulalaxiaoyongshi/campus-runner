package com.campus.runner.modules.monitor.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 业务告警状态枚举。
 *
 * 状态流转：
 * 0 未确认
 *   → 1 已确认
 *   → 2 已解决
 *
 * 0 未确认
 *   → 2 已解决
 *
 * 说明：
 * 1. 未确认告警可以直接解决。
 * 2. 已确认告警可以解决。
 * 3. 已解决告警不能再次确认或解决。
 * 4. 已忽略暂时预留，本阶段不开放忽略接口。
 */
@Getter
@AllArgsConstructor
public enum AlertStatusEnum {

    NEW(0, "未确认"),
    ACKNOWLEDGED(1, "已确认"),
    RESOLVED(2, "已解决"),
    IGNORED(3, "已忽略");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (AlertStatusEnum item : values()) {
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

        for (AlertStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}