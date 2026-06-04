package com.campus.runner.modules.location.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 地点类型枚举。
 */
@Getter
@AllArgsConstructor
public enum LocationTypeEnum {

    EXPRESS_STATION(1, "快递站"),
    DORMITORY(2, "宿舍楼"),
    TEACHING_BUILDING(3, "教学楼"),
    CANTEEN(4, "食堂"),
    PUBLIC_AREA(5, "公共区域");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }

        for (LocationTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }

        return false;
    }
}