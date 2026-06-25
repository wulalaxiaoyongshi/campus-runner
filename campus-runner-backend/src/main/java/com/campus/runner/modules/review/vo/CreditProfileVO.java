package com.campus.runner.modules.review.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * App 端信用档案 VO。
 *
 * 对应接口：
 * GET /app-api/v1/credit/me
 */
@Data
@Builder
public class CreditProfileVO {

    private Long accountId;

    private Long userId;

    private Integer creditScore;

    private String levelCode;

    private String levelText;

    private Integer accountStatus;

    private String accountStatusText;

    private Integer totalReviewCount;

    private Integer positiveCount;

    private Integer negativeCount;

    private Integer appealCount;

    private Integer appealSuccessCount;

    private Integer manualAdjustCount;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /**
     * 最近信用流水。
     */
    private List<CreditRecordVO> recentRecords;

    /**
     * 信用等级说明。
     */
    private List<CreditLevelRuleVO> levelRules;
}