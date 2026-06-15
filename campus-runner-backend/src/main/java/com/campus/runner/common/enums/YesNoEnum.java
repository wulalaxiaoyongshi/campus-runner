package com.campus.runner.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 通用是否枚举。
 */
@Getter
@AllArgsConstructor
public enum YesNoEnum {

    NO(0, "否"),
    YES(1, "是");

    private final Integer code;
    private final String desc;
}