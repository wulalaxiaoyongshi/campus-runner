package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 投诉类型。
 */
@Getter
@AllArgsConstructor
public enum ComplaintTypeEnum {

    NOT_DELIVERED(1, "未送达"),
    DELIVERY_TIMEOUT(2, "送达超时"),
    ITEM_LOST(3, "物品丢失"),
    WRONG_ITEM(4, "取错物品"),
    BAD_ATTITUDE(5, "服务态度问题"),
    CANNOT_CONTACT_RUNNER(6, "联系不上跑腿员"),
    OTHER(7, "其他");

    private final Integer code;
    private final String desc;

    public static boolean isValid(Integer code) {
        return code != null
                && Arrays.stream(values())
                .anyMatch(item -> item.code.equals(code));
    }

    public static ComplaintTypeEnum fromCode(Integer code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "未知投诉类型：" + code
                        )
                );
    }
}