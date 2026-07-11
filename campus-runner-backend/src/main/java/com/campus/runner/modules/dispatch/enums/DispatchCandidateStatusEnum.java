package com.campus.runner.modules.dispatch.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 派单候选人状态枚举。
 */
@Getter
@AllArgsConstructor
public enum DispatchCandidateStatusEnum {

    CANDIDATE(0, "候选"),
    SELECTED(1, "已选中"),
    SKIPPED(2, "已跳过");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (DispatchCandidateStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }

    public static String getDescByCode(Integer code) {
        if (code == null) {
            return "";
        }

        for (DispatchCandidateStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }

        return "";
    }
}