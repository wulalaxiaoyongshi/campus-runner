package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum AiMessageFeedbackTypeEnum {

    HELPFUL("HELPFUL", "有帮助"),
    NOT_HELPFUL("NOT_HELPFUL", "无帮助"),
    INCORRECT("INCORRECT", "不准确"),
    UNSAFE("UNSAFE", "不安全");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        for (AiMessageFeedbackTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }
}
