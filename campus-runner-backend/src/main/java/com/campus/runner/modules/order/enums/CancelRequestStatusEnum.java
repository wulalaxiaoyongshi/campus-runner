package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 取消申请状态枚举。
 */
@Getter
@AllArgsConstructor
public enum CancelRequestStatusEnum {

    PENDING(0, "待处理"),
    AGREED(1, "已同意"),
    REJECTED(2, "已拒绝"),
    REVOKED(3, "已撤销");

    private final Integer code;
    private final String desc;
}