package com.campus.runner.modules.file.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 文件状态枚举。
 */
@Getter
@AllArgsConstructor
public enum FileStatusEnum {

    DISABLED(0, "禁用"),
    NORMAL(1, "正常");

    private final Integer code;
    private final String desc;
}