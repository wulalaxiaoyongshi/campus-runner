package com.campus.runner.modules.aftersales.enums;

/**
 * 售后时间线事件类型常量。
 */
public final class AfterSalesTimelineEventTypeConstant {

    private AfterSalesTimelineEventTypeConstant() {
    }

    public static final String CASE_CREATED =
            "CASE_CREATED";

    public static final String SOURCE_SYNCED =
            "SOURCE_SYNCED";

    public static final String EVIDENCE_ADDED =
            "EVIDENCE_ADDED";

    public static final String CASE_CANCELLED =
            "CASE_CANCELLED";

    public static final String CASE_ASSIGNED =
            "CASE_ASSIGNED";

    public static final String NOTE_ADDED =
            "NOTE_ADDED";

    public static final String CASE_CLOSED =
            "CASE_CLOSED";

    public static final String STATUS_CHANGED =
            "STATUS_CHANGED";

    public static final String COMPLAINT_UPDATED =
            "COMPLAINT_UPDATED";

    public static final String REFUND_UPDATED =
            "REFUND_UPDATED";

    public static final String ORDER_CANCEL_UPDATED =
            "ORDER_CANCEL_UPDATED";

    public static final String REVIEW_APPEAL_UPDATED =
            "REVIEW_APPEAL_UPDATED";
}