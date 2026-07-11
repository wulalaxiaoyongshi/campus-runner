package com.campus.runner.modules.dispatch.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 推荐反馈 VO。
 */
@Data
public class RecommendationFeedbackVO {

    private Long feedbackId;

    private String feedbackNo;

    private Long recommendationId;

    private String recommendationNo;

    private Long runnerId;

    private Long orderId;

    private String orderNo;

    private String feedbackType;

    private String feedbackTypeName;

    private String feedbackRemark;

    private LocalDateTime createTime;
}