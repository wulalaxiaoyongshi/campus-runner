package com.campus.runner.modules.user.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 用户性别枚举。
 *
 * 对应 sys_user.gender：
 * 0 未知
 * 1 男
 * 2 女
 */
@Getter
@AllArgsConstructor
public enum GenderEnum {

    UNKNOWN(0, "未知"),
    MALE(1, "男"),
    FEMALE(2, "女");

    private final Integer code;

    private final String desc;

    /**
     * 判断性别编码是否合法。
     *
     * @param code 性别编码
     * @return true 合法，false 不合法
     */
    public static boolean isValid(Integer code) {
        if (code == null) {
            return true;
        }

        for (GenderEnum item : values()) {
            if (item.getCode().equals(code)) {
                return true;
            }
        }

        return false;
    }
}