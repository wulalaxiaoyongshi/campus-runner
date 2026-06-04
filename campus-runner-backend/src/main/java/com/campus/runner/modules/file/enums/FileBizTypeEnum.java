package com.campus.runner.modules.file.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 文件业务类型枚举。
 */
@Getter
@AllArgsConstructor
public enum FileBizTypeEnum {

    STUDENT_CARD(1, "学生证照片"),
    COMPLAINT_EVIDENCE(2, "投诉证据"),
    PICKUP_PROOF(3, "取件凭证"),
    DELIVERY_PROOF(4, "送达凭证"),
    OTHER(5, "其他");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (FileBizTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}