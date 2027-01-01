package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum AiCustomerSessionStatusEnum {

    AI_ACTIVE("AI_ACTIVE", "AI服务中"),
    WAITING_HUMAN("WAITING_HUMAN", "等待人工"),
    HUMAN_ACTIVE("HUMAN_ACTIVE", "人工处理中"),
    RESOLVED("RESOLVED", "已解决"),
    CLOSED("CLOSED", "已关闭");

    private final String code;
    private final String desc;

    public static boolean isOpen(String code) {
        return AI_ACTIVE.code.equals(code)
                || WAITING_HUMAN.code.equals(code)
                || HUMAN_ACTIVE.code.equals(code);
    }

    public static String getDesc(String code) {
        for (AiCustomerSessionStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}
