package com.campus.runner.modules.timeout.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单超时动作枚举。
 */
@Getter
@AllArgsConstructor
public enum OrderTimeoutActionEnum {

    AUTO_CLOSE_ORDER(1, "自动关闭订单"),
    ALERT_ONLY(2, "仅生成告警"),
    RECORD_ONLY(3, "仅记录任务");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (OrderTimeoutActionEnum item : values()) {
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

        for (OrderTimeoutActionEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}