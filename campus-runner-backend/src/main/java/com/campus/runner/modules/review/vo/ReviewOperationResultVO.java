package com.campus.runner.modules.review.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评价后台操作结果 VO。
 */
@Data
@Builder
public class ReviewOperationResultVO {

    private Long reviewId;

    private String reviewNo;

    private Long orderId;

    private String orderNo;

    private Integer visibility;

    private String visibilityText;

    private Integer reviewStatus;

    private String reviewStatusText;

    private Integer version;

    private LocalDateTime operationTime;

    private String message;
}