package com.campus.runner.modules.review.enums;

/**
 * P03 评价与信用体系 Outbox 事件类型常量。
 *
 * 这些事件会写入 P02 已经建好的 outbox_event 表。
 */
public final class ReviewOutboxEventTypeConstant {

    private ReviewOutboxEventTypeConstant() {
    }

    public static final String REVIEW_CREATED =
            "REVIEW_CREATED";

    public static final String REVIEW_VISIBILITY_CHANGED =
            "REVIEW_VISIBILITY_CHANGED";

    public static final String REVIEW_APPEAL_CREATED =
            "REVIEW_APPEAL_CREATED";

    public static final String REVIEW_APPEAL_HANDLED =
            "REVIEW_APPEAL_HANDLED";

    public static final String CREDIT_SCORE_CHANGED =
            "CREDIT_SCORE_CHANGED";
}