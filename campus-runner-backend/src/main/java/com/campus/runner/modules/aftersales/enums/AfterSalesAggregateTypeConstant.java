package com.campus.runner.modules.aftersales.enums;

/**
 * P04 Outbox 聚合类型常量。
 */
public final class AfterSalesAggregateTypeConstant {

    private AfterSalesAggregateTypeConstant() {
    }

    public static final String AFTER_SALES_CASE =
            "AFTER_SALES_CASE";

    public static final String COMPLAINT =
            "COMPLAINT";

    public static final String REFUND =
            "REFUND";

    public static final String ORDER_CANCEL =
            "ORDER_CANCEL";

    public static final String REVIEW_APPEAL =
            "REVIEW_APPEAL";
}