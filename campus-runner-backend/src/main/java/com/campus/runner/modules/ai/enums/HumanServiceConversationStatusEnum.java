package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum HumanServiceConversationStatusEnum {

    WAITING("WAITING", "等待接管"),
    ACTIVE("ACTIVE", "处理中"),
    TRANSFERRED("TRANSFERRED", "已转派"),
    RESOLVED("RESOLVED", "已解决"),
    CLOSED("CLOSED", "已关闭");

    private final String code;
    private final String desc;

    public static boolean isOpen(String code) {
        return WAITING.code.equals(code)
                || ACTIVE.code.equals(code)
                || TRANSFERRED.code.equals(code);
    }

    public static String getDesc(String code) {
        for (HumanServiceConversationStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}
