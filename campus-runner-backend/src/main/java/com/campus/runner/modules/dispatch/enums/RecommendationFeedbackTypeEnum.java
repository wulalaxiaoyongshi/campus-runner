package com.campus.runner.modules.dispatch.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 推荐反馈类型枚举。
 */
@Getter
@AllArgsConstructor
public enum RecommendationFeedbackTypeEnum {

    VIEW("VIEW", "曝光"),
    CLICK("CLICK", "点击"),
    IGNORE("IGNORE", "忽略"),
    ACCEPT("ACCEPT", "接单"),
    DISLIKE("DISLIKE", "不感兴趣");

    private final String code;
    private final String desc;

    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }

        for (RecommendationFeedbackTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }

    public static String getDescByCode(String code) {
        if (code == null || code.isBlank()) {
            return "";
        }

        for (RecommendationFeedbackTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }

    public static boolean shouldMarkRecommendationClicked(String code) {
        return CLICK.code.equals(code)
                || VIEW.code.equals(code);
    }

    public static boolean shouldMarkRecommendationIgnored(String code) {
        return IGNORE.code.equals(code)
                || DISLIKE.code.equals(code);
    }

    public static boolean shouldMarkRecommendationAccepted(String code) {
        return ACCEPT.code.equals(code);
    }
}