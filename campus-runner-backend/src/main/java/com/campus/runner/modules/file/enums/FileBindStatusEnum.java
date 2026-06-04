package com.campus.runner.modules.file.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 文件绑定状态枚举。
 */
@Getter
@AllArgsConstructor
public enum FileBindStatusEnum {

    UNBOUND(0, "未绑定业务"),
    BOUND(1, "已绑定业务");

    private final Integer code;
    private final String desc;
}