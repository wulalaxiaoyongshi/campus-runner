package com.campus.runner.modules.timeout.enums;

/**
 * Outbox 事件类型常量。
 */
public final class OutboxEventTypeConstant {

    private OutboxEventTypeConstant() {
    }

    /**
     * 订单超时任务已创建。
     */
    public static final String ORDER_TIMEOUT_CREATED =
            "ORDER_TIMEOUT_CREATED";
}