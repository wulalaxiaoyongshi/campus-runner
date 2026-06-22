package com.campus.runner.modules.timeout.enums;

/**
 * Outbox 聚合类型常量。
 *
 * aggregateType 的作用：
 * 1. 标识这条事件属于哪个业务聚合。
 * 2. 方便后台排查 Outbox 事件。
 * 3. 方便后续补偿扫描按业务聚合查询。
 */
public final class OutboxAggregateTypeConstant {

    private OutboxAggregateTypeConstant() {
    }

    /**
     * 订单聚合。
     */
    public static final String ORDER =
            "ORDER";

    /**
     * 订单超时任务聚合。
     */
    public static final String ORDER_TIMEOUT_TASK =
            "ORDER_TIMEOUT_TASK";
}