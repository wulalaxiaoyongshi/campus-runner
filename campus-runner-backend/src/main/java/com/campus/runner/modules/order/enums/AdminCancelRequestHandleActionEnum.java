package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 管理员处理订单取消申请的动作。
 */
@Getter
@AllArgsConstructor
public enum AdminCancelRequestHandleActionEnum {

    /**
     * 同意取消申请。
     *
     * 处理结果：
     * 1. 订单变为已取消；
     * 2. 已支付资金全额退款；
     * 3. 取消申请变为已同意。
     */
    AGREE("AGREE", "同意取消"),

    /**
     * 驳回取消申请。
     *
     * 处理结果：
     * 1. 订单恢复到申请取消前的状态；
     * 2. 资金继续冻结；
     * 3. 取消申请变为已驳回。
     */
    REJECT("REJECT", "驳回取消");

    private final String code;
    private final String desc;

    /**
     * 判断动作编码是否合法。
     */
    public static boolean isValid(String code) {
        if (code == null) {
            return false;
        }

        return Arrays.stream(values())
                .anyMatch(item ->
                        item.code.equalsIgnoreCase(code)
                );
    }

    /**
     * 根据编码获取枚举。
     */
    public static AdminCancelRequestHandleActionEnum fromCode(
            String code) {

        return Arrays.stream(values())
                .filter(item ->
                        item.code.equalsIgnoreCase(code)
                )
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "未知取消申请处理动作：" + code
                        )
                );
    }
}