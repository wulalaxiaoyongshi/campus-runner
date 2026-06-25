package com.campus.runner.modules.review.enums;

/**
 * 信用流水业务类型常量。
 *
 * 对应 credit_record.biz_type。
 */
public final class CreditBizTypeConstant {

    private CreditBizTypeConstant() {
    }

    /**
     * 订单评价。
     */
    public static final String ORDER_REVIEW =
            "ORDER_REVIEW";

    /**
     * 评价申诉。
     */
    public static final String REVIEW_APPEAL =
            "REVIEW_APPEAL";

    /**
     * 管理员人工调整。
     */
    public static final String ADMIN_ADJUST =
            "ADMIN_ADJUST";
}