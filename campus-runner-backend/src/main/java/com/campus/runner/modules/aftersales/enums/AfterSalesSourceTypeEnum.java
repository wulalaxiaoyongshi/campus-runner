package com.campus.runner.modules.aftersales.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 售后来源类型枚举。
 *
 * 对应 after_sales_case.source_type。
 */
@Getter
@AllArgsConstructor
public enum AfterSalesSourceTypeEnum {

    COMPLAINT("COMPLAINT", "投诉"),
    ORDER_CANCEL("ORDER_CANCEL", "订单取消申请"),
    REFUND("REFUND", "退款记录"),
    REVIEW_APPEAL("REVIEW_APPEAL", "评价申诉"),
    OTHER("OTHER", "其他");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return getByCode(code) != null;
    }

    public static String getDesc(String code) {
        AfterSalesSourceTypeEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static AfterSalesSourceTypeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }

        for (AfterSalesSourceTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}