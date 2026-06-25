package com.campus.runner.modules.review.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单评价状态 VO。
 *
 * 对应接口：
 * GET /app-api/v1/orders/{orderId}/review-status
 */
@Data
@Builder
public class ReviewStatusVO {

    private Long orderId;

    private String orderNo;

    private Integer orderStatus;

    private String orderStatusText;

    /**
     * 当前登录人角色：
     * 1用户，2跑腿员。
     */
    private Integer currentRole;

    private String currentRoleText;

    /**
     * 当前登录人是否已经评价。
     */
    private Boolean reviewed;

    private Long reviewId;

    /**
     * 是否可以评价。
     */
    private Boolean canReview;

    /**
     * 不能评价原因。
     */
    private String cannotReviewReason;

    private LocalDateTime reviewDeadline;

    /**
     * 用户方是否已评价。
     */
    private Boolean userReviewed;

    private Long userReviewId;

    /**
     * 跑腿员方是否已评价。
     */
    private Boolean runnerReviewed;

    private Long runnerReviewId;
}