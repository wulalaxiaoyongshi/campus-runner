package com.campus.runner.modules.review.enums;

/**
 * P03 Outbox 聚合类型常量。
 *
 * 对应 outbox_event.aggregate_type。
 */
public final class ReviewAggregateTypeConstant {

    private ReviewAggregateTypeConstant() {
    }

    /**
     * 订单评价聚合。
     */
    public static final String ORDER_REVIEW =
            "ORDER_REVIEW";

    /**
     * 评价申诉聚合。
     */
    public static final String REVIEW_APPEAL =
            "REVIEW_APPEAL";

    /**
     * 信用账户聚合。
     */
    public static final String CREDIT_ACCOUNT =
            "CREDIT_ACCOUNT";
}