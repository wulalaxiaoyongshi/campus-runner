package com.campus.runner.modules.dispatch.engine;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 派单候选人评分结果。
 */
@Data
@Builder
public class DispatchCandidateScoreResult {

    private Long runnerId;

    private String runnerName;

    private String runnerPhone;

    /**
     * 跑腿员到取件点距离。
     */
    private BigDecimal distanceMeters;

    private BigDecimal distanceScore;

    private BigDecimal ratingScore;

    private BigDecimal creditScore;

    private BigDecimal activityScore;

    private BigDecimal totalScore;

    /**
     * 是否在最大派单距离内。
     */
    private Boolean withinDispatchDistance;

    /**
     * 推荐/派单理由。
     */
    private String reasonText;

    /**
     * 评分明细 JSON。
     */
    private String scoreDetailJson;
}