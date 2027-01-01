package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum AiCustomerEntrySceneEnum {

    HELP_CENTER("HELP_CENTER", "帮助中心"),
    ORDER_DETAIL("ORDER_DETAIL", "订单详情"),
    WALLET("WALLET", "钱包"),
    WITHDRAW("WITHDRAW", "提现"),
    COMPLAINT("COMPLAINT", "投诉"),
    OTHER("OTHER", "其他");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        return getByCode(code) != null;
    }

    public static String getDesc(String code) {
        AiCustomerEntrySceneEnum item = getByCode(code);
        return item == null ? "-" : item.desc;
    }

    public static AiCustomerEntrySceneEnum getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (AiCustomerEntrySceneEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
