package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 评价申诉原因类型枚举。
 */
@Getter
@AllArgsConstructor
public enum ReviewAppealReasonTypeEnum {

    CONTENT_FALSE(1, "内容不实"),
    MALICIOUS_NEGATIVE(2, "恶意差评"),
    INSUFFICIENT_EVIDENCE(3, "证据不足"),
    OTHER(4, "其他");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        ReviewAppealReasonTypeEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static ReviewAppealReasonTypeEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (ReviewAppealReasonTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}