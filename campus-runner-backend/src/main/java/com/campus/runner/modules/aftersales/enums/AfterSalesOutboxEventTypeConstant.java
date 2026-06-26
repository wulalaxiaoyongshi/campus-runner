package com.campus.runner.modules.aftersales.enums;

/**
 * P04 Outbox 事件类型常量。
 *
 * 事件写入 P02 的 outbox_event 表。
 */
public final class AfterSalesOutboxEventTypeConstant {

    private AfterSalesOutboxEventTypeConstant() {
    }

    public static final String CASE_CREATED =
            "AFTER_SALES_CASE_CREATED";

    public static final String EVIDENCE_ADDED =
            "AFTER_SALES_EVIDENCE_ADDED";

    public static final String CASE_CANCELLED =
            "AFTER_SALES_CASE_CANCELLED";

    public static final String CASE_ASSIGNED =
            "AFTER_SALES_CASE_ASSIGNED";

    public static final String NOTE_ADDED =
            "AFTER_SALES_NOTE_ADDED";

    public static final String CASE_CLOSED =
            "AFTER_SALES_CASE_CLOSED";

    public static final String SOURCE_SYNCED =
            "AFTER_SALES_SOURCE_SYNCED";
}