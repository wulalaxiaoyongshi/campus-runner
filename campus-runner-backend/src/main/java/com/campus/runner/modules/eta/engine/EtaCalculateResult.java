package com.campus.runner.modules.eta.engine;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * ETA 计算结果。
 *
 * 引擎只返回计算结果。
 * 保存数据库、写 Redis、发 MQ 都在 Service 层做。
 */
@Data
@Builder
public class EtaCalculateResult {

    /**
     * 预计距离，单位米。
     */
    private Integer distanceMeters;

    /**
     * 预计取件分钟数。
     */
    private Integer pickupMinutes;

    /**
     * 预计配送分钟数。
     */
    private Integer deliveryMinutes;

    /**
     * 预计总分钟数。
     */
    private Integer totalMinutes;

    /**
     * 置信区间低值。
     */
    private Integer confidenceLowMinutes;

    /**
     * 置信区间高值。
     */
    private Integer confidenceHighMinutes;

    /**
     * 预计取件时间。
     */
    private LocalDateTime predictedPickupAt;

    /**
     * 预计送达时间。
     */
    private LocalDateTime predictedDeliveryAt;

    /**
     * 可信度：HIGH / MEDIUM / LOW。
     */
    private String confidenceLevel;

    /**
     * 模型模式。
     */
    private String modelMode;

    /**
     * 模型版本。
     */
    private String modelVersion;

    /**
     * 影响因子。
     *
     * 后续会转成 factors_json 存入 eta_prediction。
     */
    private Map<String, Object> factors;
}