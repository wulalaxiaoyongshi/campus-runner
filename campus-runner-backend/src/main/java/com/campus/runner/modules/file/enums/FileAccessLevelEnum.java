package com.campus.runner.modules.file.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 文件访问级别枚举。
 */
@Getter
@AllArgsConstructor
public enum FileAccessLevelEnum {

    PRIVATE(1, "私有"),
    PUBLIC(2, "公开");

    private final Integer code;
    private final String desc;
}