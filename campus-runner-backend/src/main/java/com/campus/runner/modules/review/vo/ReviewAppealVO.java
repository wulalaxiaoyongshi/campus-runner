package com.campus.runner.modules.review.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评价申诉 VO。
 */
@Data
@Builder
public class ReviewAppealVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String appealNo;

    private Long reviewId;

    private Long orderId;

    private String orderNo;

    private Long appellantId;

    private Integer appellantRole;

    private String appellantRoleText;

    private String appellantName;

    private Integer reasonType;

    private String reasonTypeText;

    private String reason;

    private Integer appealStatus;

    private String appealStatusText;

    private Integer decision;

    private String decisionText;

    private String handleResult;

    private Integer creditCorrection;

    private Long handlerAdminId;

    private String handlerAdminName;

    private LocalDateTime handleTime;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /**
     * 关联评价摘要。
     */
    private ReviewVO review;
}