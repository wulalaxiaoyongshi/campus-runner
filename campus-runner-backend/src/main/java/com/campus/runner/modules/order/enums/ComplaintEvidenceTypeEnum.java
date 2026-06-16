package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ComplaintEvidenceTypeEnum {

    IMAGE(1, "图片"),
    CHAT_SCREENSHOT(2, "聊天记录截图"),
    OTHER(3, "其他");

    private final Integer code;
    private final String desc;
}