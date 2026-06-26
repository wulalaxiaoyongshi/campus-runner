package com.campus.runner.modules.aftersales.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 售后案件类型枚举。
 */
@Getter
@AllArgsConstructor
public enum AfterSalesCaseTypeEnum {

    COMPLAINT(1, "投诉"),
    ORDER_CANCEL(2, "订单取消"),
    REFUND(3, "退款"),
    REVIEW_APPEAL(4, "评价申诉"),
    OTHER(5, "其他");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        AfterSalesCaseTypeEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static AfterSalesCaseTypeEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (AfterSalesCaseTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}