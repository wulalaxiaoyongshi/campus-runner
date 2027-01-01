package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum AiHandoffReasonEnum {

    USER_REQUEST("USER_REQUEST", "用户请求"),
    LOW_CONFIDENCE("LOW_CONFIDENCE", "低置信度"),
    TOOL_FAILED("TOOL_FAILED", "工具失败"),
    RISK_CONTENT("RISK_CONTENT", "风险内容"),
    COMPLAINT("COMPLAINT", "投诉"),
    OTHER("OTHER", "其他");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        for (AiHandoffReasonEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }

    public static String getDesc(String code) {
        for (AiHandoffReasonEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}
