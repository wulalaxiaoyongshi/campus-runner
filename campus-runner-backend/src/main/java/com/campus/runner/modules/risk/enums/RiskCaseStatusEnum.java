package com.campus.runner.modules.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RiskCaseStatusEnum {

    WAIT_ASSIGN(0, "待分派"),
    WAIT_HANDLE(1, "待处理"),
    HANDLING(2, "处理中"),
    HANDLED(3, "已处理"),
    REJECTED(4, "已驳回"),
    CLOSED(5, "已关闭");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }
        for (RiskCaseStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static boolean canAssign(Integer code) {
        return WAIT_ASSIGN.code.equals(code)
                || WAIT_HANDLE.code.equals(code)
                || HANDLING.code.equals(code);
    }

    public static boolean canHandle(Integer code) {
        return WAIT_HANDLE.code.equals(code)
                || HANDLING.code.equals(code);
    }

    public static boolean isFinished(Integer code) {
        return HANDLED.code.equals(code)
                || REJECTED.code.equals(code)
                || CLOSED.code.equals(code);
    }

    public static String getDesc(Integer code) {
        for (RiskCaseStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}