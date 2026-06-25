package com.campus.runner.modules.review.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 评价分页 VO。
 */
@Data
@Builder
public class ReviewPageVO {

    private Long id;

    private String reviewNo;

    private Long orderId;

    private String orderNo;

    private Long reviewerId;

    private Integer reviewerRole;

    private String reviewerRoleText;

    private String reviewerName;

    private Long revieweeId;

    private Integer revieweeRole;

    private String revieweeRoleText;

    private String revieweeName;

    private Integer rating;

    private String content;

    private List<String> tags;

    private Integer anonymousFlag;

    private Integer visibility;

    private String visibilityText;

    private Integer reviewStatus;

    private String reviewStatusText;

    private Integer creditImpact;

    private LocalDateTime createTime;
}