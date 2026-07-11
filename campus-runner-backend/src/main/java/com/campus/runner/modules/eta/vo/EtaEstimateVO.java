package com.campus.runner.modules.eta.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ETA 估算返回对象。
 *
 * App 下单前估算、订单最新 ETA 都可以复用这个 VO。
 */
@Data
public class EtaEstimateVO {

    /**
     * ETA 预测记录 ID。
     */
    private Long predictionId;

    /**
     * ETA 预测编号。
     */
    private String predictionNo;

    /**
     * 订单 ID。
     *
     * 下单前估算时为空。
     */
    private Long orderId;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 用户 ID。
     */
    private Long userId;

    /**
     * 跑腿员 ID。
     */
    private Long runnerId;

    /**
     * 分类 ID。
     */
    private Long categoryId;

    /**
     * 取件地点 ID。
     */
    private Long pickupLocationId;

    /**
     * 送达地点 ID。
     */
    private Long deliveryLocationId;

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
     *
     * 前端可以直接展示：
     * 预计 25 分钟送达。
     */
    private Integer estimatedMinutes;

    /**
     * 置信区间低值。
     */
    private Integer minMinutes;

    /**
     * 置信区间高值。
     */
    private Integer maxMinutes;

    /**
     * 预计取件时间。
     */
    private LocalDateTime predictedPickupAt;

    /**
     * 预计送达时间。
     */
    private LocalDateTime predictedDeliveryAt;

    /**
     * 模型模式。
     */
    private String modelMode;

    /**
     * 模型模式名称。
     */
    private String modelModeName;

    /**
     * 模型版本。
     */
    private String modelVersion;

    /**
     * 触发类型。
     */
    private String triggerType;

    /**
     * 触发类型名称。
     */
    private String triggerTypeName;

    /**
     * 影响因子 JSON。
     *
     * 用于前端展示或排查：
     * 为什么是这个 ETA。
     */
    private String factorsJson;

    /**
     * 可信度描述。
     *
     * 例如：高、中、低。
     */
    private String confidenceLevel;

    /**
     * 误差分钟数。
     *
     * 订单完成后回填时才有。
     */
    private BigDecimal absoluteErrorMinutes;

    /**
     * 创建时间。
     */
    private LocalDateTime createTime;
}