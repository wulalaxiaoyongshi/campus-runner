package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum OrderProofTypeEnum {

    PICKUP(1, "取件凭证"),
    DELIVERED(2, "送达凭证"),
    COMPLAINT(3, "投诉证据"),
    OTHER(4, "其他");

    private final Integer code;
    private final String desc;
}