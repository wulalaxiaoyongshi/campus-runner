package com.campus.runner.modules.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;
import java.util.Set;

/**
 * 投诉状态。
 */
@Getter
@AllArgsConstructor
public enum ComplaintStatusEnum {

    PENDING(0, "待处理"),
    PROCESSING(1, "处理中"),
    REFUNDED(2, "已退款"),
    SETTLED(3, "已结算"),
    REJECTED(4, "已驳回"),
    CLOSED(5, "已关闭");

    private final Integer code;
    private final String desc;

    private static final Set<Integer> ACTIVE_STATUSES =
            Set.of(
                    PENDING.code,
                    PROCESSING.code
            );

    private static final Set<Integer> FINAL_STATUSES =
            Set.of(
                    REFUNDED.code,
                    SETTLED.code,
                    REJECTED.code,
                    CLOSED.code
            );

    public static boolean isValid(Integer code) {
        return code != null
                && Arrays.stream(values())
                .anyMatch(item -> item.code.equals(code));
    }

    public static boolean isActive(Integer code) {
        return code != null
                && ACTIVE_STATUSES.contains(code);
    }

    public static boolean isFinal(Integer code) {
        return code != null
                && FINAL_STATUSES.contains(code);
    }

    public static ComplaintStatusEnum fromCode(Integer code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "未知投诉状态：" + code
                        )
                );
    }
}