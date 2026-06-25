package com.campus.runner.modules.review.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 评价证据类型枚举。
 */
@Getter
@AllArgsConstructor
public enum ReviewEvidenceTypeEnum {

    IMAGE(1, "图片"),
    FILE(2, "文件"),
    OTHER(3, "其他");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return getByCode(code) != null;
    }

    public static String getDesc(Integer code) {
        ReviewEvidenceTypeEnum item = getByCode(code);
        return item == null ? "" : item.getDesc();
    }

    public static ReviewEvidenceTypeEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }

        for (ReviewEvidenceTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }

        return null;
    }
}