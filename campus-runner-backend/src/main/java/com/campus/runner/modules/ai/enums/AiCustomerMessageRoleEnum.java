package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum AiCustomerMessageRoleEnum {

    USER("USER", "用户"),
    ASSISTANT("ASSISTANT", "AI助手"),
    SYSTEM("SYSTEM", "系统"),
    TOOL("TOOL", "工具"),
    HUMAN_AGENT("HUMAN_AGENT", "人工客服");

    private final String code;
    private final String desc;

    public static String getDesc(String code) {
        for (AiCustomerMessageRoleEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}
