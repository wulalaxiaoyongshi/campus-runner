package com.campus.runner.modules.aftersales.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 售后案件状态枚举。
 */
@Getter
@AllArgsConstructor
public enum AfterSalesCaseStatusEnum {

    SUBMITTED(0, "已提交"),
    WAIT_EVIDENCE(1, "待补充证据"),
    PROCESSING(2, "处理中"),
    WAIT_USER_CONFIRM(3, "待用户确认"),
    RESOLVED(4, "已解决"),
    CLOSED(5, "已关闭"),
    REJECTED(6, "已驳回"),
    CANCELLED(7, "已取消");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    /**
     * 是否可以分派。
     */
    public static boolean canAssign(Integer code) {
        return SUBMITTED.code.equals(code)
                || WAIT_EVIDENCE.code.equals(code)
                || PROCESSING.code.equals(code)
                || WAIT_USER_CONFIRM.code.equals(code);
    }

    /**
     * 是否可以添加后台备注。
     */
    public static boolean canAddNote(Integer code) {
        return !isFinished(code);
    }

    /**
     * 是否可以关闭。
     */
    public static boolean canClose(Integer code) {
        return SUBMITTED.code.equals(code)
                || WAIT_EVIDENCE.code.equals(code)
                || PROCESSING.code.equals(code)
                || WAIT_USER_CONFIRM.code.equals(code)
                || RESOLVED.code.equals(code);
    }

    /**
     * App 端是否可以撤回。
     */
    public static boolean canCancelByApplicant(Integer code) {
        return SUBMITTED.code.equals(code)
                || WAIT_EVIDENCE.code.equals(code)
                || PROCESSING.code.equals(code);
    }

    /**
     * 是否终态。
     */
    public static boolean isFinished(Integer code) {
        return RESOLVED.code.equals(code)
                || CLOSED.code.equals(code)
                || REJECTED.code.equals(code)
                || CANCELLED.code.equals(code);
    }

    public static String getDesc(Integer code) {
        AfterSalesCaseStatusEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static AfterSalesCaseStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (AfterSalesCaseStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}