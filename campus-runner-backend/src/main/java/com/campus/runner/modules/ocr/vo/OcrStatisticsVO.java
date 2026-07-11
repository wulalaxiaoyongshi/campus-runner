package com.campus.runner.modules.ocr.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * OCR 统计指标 VO。
 *
 * 对应接口：
 * GET /admin-api/v1/ocr/statistics
 */
@Data
public class OcrStatisticsVO {

    /**
     * 总任务数。
     */
    private Long totalCount;

    /**
     * 今日任务数。
     */
    private Long todayCount;

    /**
     * 成功任务数。
     */
    private Long successCount;

    /**
     * 失败任务数。
     */
    private Long failedCount;

    /**
     * 待人工复核任务数。
     */
    private Long manualReviewCount;

    /**
     * 已驳回任务数。
     */
    private Long rejectedCount;

    /**
     * 处理中任务数。
     */
    private Long processingCount;

    /**
     * 成功率。
     */
    private BigDecimal successRate;

    /**
     * 平均质量分。
     */
    private BigDecimal avgQualityScore;
}