package com.campus.runner.modules.review.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 评价详情 VO。
 */
@Data
@Builder
public class ReviewVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String reviewNo;

    private Long orderId;

    private String orderNo;

    private Long reviewerId;

    private Integer reviewerRole;

    private String reviewerRoleText;

    /**
     * 评价人展示名。
     *
     * 匿名评价对外展示时可以返回“匿名用户”。
     */
    private String reviewerName;

    private Long revieweeId;

    private Integer revieweeRole;

    private String revieweeRoleText;

    private String revieweeName;

    private Integer rating;

    private String content;

    private List<String> tags;

    private Integer anonymousFlag;

    private Boolean anonymous;

    private Integer visibility;

    private String visibilityText;

    private Integer reviewStatus;

    private String reviewStatusText;

    private Integer creditImpact;

    private LocalDateTime editableUntil;

    private LocalDateTime appealDeadline;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private List<ReviewEvidenceVO> evidences;
}