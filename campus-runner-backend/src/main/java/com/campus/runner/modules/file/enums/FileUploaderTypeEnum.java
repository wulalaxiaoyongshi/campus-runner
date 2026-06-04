package com.campus.runner.modules.file.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 文件上传人类型枚举。
 */
@Getter
@AllArgsConstructor
public enum FileUploaderTypeEnum {

    APP_USER(1, "小程序用户"),
    ADMIN_USER(2, "管理员");

    private final Integer code;
    private final String desc;
}