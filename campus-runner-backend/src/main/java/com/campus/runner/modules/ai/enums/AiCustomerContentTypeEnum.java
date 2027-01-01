package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum AiCustomerContentTypeEnum {

    TEXT("TEXT", "文本"),
    IMAGE("IMAGE", "图片"),
    FILE("FILE", "文件"),
    SYSTEM("SYSTEM", "系统");

    private final String code;
    private final String desc;
}
