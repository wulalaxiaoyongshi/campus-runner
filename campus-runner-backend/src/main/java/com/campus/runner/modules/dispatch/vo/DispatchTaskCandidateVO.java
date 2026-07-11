package com.campus.runner.modules.dispatch.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 派单候选跑腿员 VO。
 */
@Data
public class DispatchTaskCandidateVO {

    private Long id;

    private Long taskId;

    private String taskNo;

    private Long orderId;

    private String orderNo;

    private Long runnerId;

    private String runnerName;

    private String runnerPhone;

    private BigDecimal distanceMeters;

    private BigDecimal distanceScore;

    private BigDecimal ratingScore;

    private BigDecimal creditScore;

    private BigDecimal activityScore;

    private BigDecimal totalScore;

    private String scoreDetailJson;

    private Integer candidateStatus;

    private String candidateStatusName;

    private LocalDateTime createTime;
}