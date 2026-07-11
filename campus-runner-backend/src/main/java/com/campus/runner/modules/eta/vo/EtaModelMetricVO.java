package com.campus.runner.modules.eta.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ETA 模型指标返回对象。
 */
@Data
public class EtaModelMetricVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String modelVersion;

    /**
     * 样本数量。
     */
    private Long sampleCount;

    /**
     * 平均绝对误差分钟数。
     */
    private BigDecimal maeMinutes;

    /**
     * 均方根误差分钟数。
     */
    private BigDecimal rmseMinutes;

    /**
     * 10分钟内准确率。
     */
    private BigDecimal within10MinutesRate;

    /**
     * P50 误差分钟数。
     */
    private BigDecimal p50ErrorMinutes;

    /**
     * P90 误差分钟数。
     */
    private BigDecimal p90ErrorMinutes;

    private LocalDateTime periodStart;

    private LocalDateTime periodEnd;

    private Long sourceJobId;

    private LocalDateTime createTime;
}