package com.campus.runner.modules.ocr.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * OCR 提交人类型枚举。
 */
@Getter
@AllArgsConstructor
public enum OcrSubmitUserTypeEnum {

    APP_USER(1, "小程序用户"),
    ADMIN_USER(2, "管理员");

    private final Integer code;
    private final String desc;
}