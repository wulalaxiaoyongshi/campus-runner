package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 管理员投诉处理动作。
 */
@Getter
@AllArgsConstructor
public enum ComplaintHandleActionEnum {

    /**
     * 全额退款或指定金额退款。
     */
    REFUND(
            "REFUND",
            ComplaintStatusEnum.REFUNDED.getCode(),
            "退款"
    ),

    /**
     * 判定跑腿员履约成功，进行订单结算。
     */
    SETTLE(
            "SETTLE",
            ComplaintStatusEnum.SETTLED.getCode(),
            "结算"
    ),

    /**
     * 驳回投诉，订单恢复为待确认。
     */
    REJECT(
            "REJECT",
            ComplaintStatusEnum.REJECTED.getCode(),
            "驳回"
    ),

    /**
     * 关闭投诉和订单。
     */
    CLOSE(
            "CLOSE",
            ComplaintStatusEnum.CLOSED.getCode(),
            "关闭"
    );

    private final String code;
    private final Integer targetComplaintStatus;
    private final String desc;

    public static boolean isValid(String code) {
        return code != null
                && Arrays.stream(values())
                .anyMatch(item ->
                        item.code.equalsIgnoreCase(code)
                );
    }

    public static ComplaintHandleActionEnum fromCode(
            String code) {

        return Arrays.stream(values())
                .filter(item ->
                        item.code.equalsIgnoreCase(code)
                )
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "未知投诉处理动作：" + code
                        )
                );
    }
}