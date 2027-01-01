package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum UnansweredQuestionReasonEnum {

    NO_RETRIEVAL("NO_RETRIEVAL", "无知识命中"),
    LOW_CONFIDENCE("LOW_CONFIDENCE", "低置信度"),
    TOOL_FAILED("TOOL_FAILED", "工具失败"),
    HUMAN_HANDOFF("HUMAN_HANDOFF", "转人工");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        for (UnansweredQuestionReasonEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }
}
