package com.campus.runner.modules.eta.engine;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ETA 计算上下文。
 *
 * 业务含义：
 * 一次 ETA 计算需要的所有参数，都放在这里。
 *
 * 为什么要有这个类：
 * 1. App 下单前估算和订单中最新 ETA 可以复用同一个引擎。
 * 2. 后续如果接 AI 模型服务，可以直接把这个上下文作为特征输入。
 * 3. Service 负责查数据库，引擎只负责计算，职责清晰。
 */
@Data
@Builder
public class EtaContext {

    private Long schoolId;

    private Long campusId;

    private Long userId;

    private Long runnerId;

    private Long orderId;

    private String orderNo;

    private Long categoryId;

    private Long pickupLocationId;

    private Long deliveryLocationId;

    private String pickupAddressDetail;

    private String deliveryAddressDetail;

    private BigDecimal itemWeightKg;

    /**
     * 订单状态。
     *
     * 下单前估算时为空。
     */
    private Integer orderStatus;

    /**
     * 触发类型。
     *
     * 例如：
     * PRE_ORDER、ORDER_CREATED、ORDER_ACCEPTED、PICKED_UP、LOCATION_UPDATED、MANUAL。
     */
    private String triggerType;

    /**
     * 取件点经度。
     */
    private BigDecimal pickupLongitude;

    /**
     * 取件点纬度。
     */
    private BigDecimal pickupLatitude;

    /**
     * 送达点经度。
     */
    private BigDecimal deliveryLongitude;

    /**
     * 送达点纬度。
     */
    private BigDecimal deliveryLatitude;

    /**
     * 跑腿员当前位置经度。
     *
     * 下单前估算时为空。
     */
    private BigDecimal runnerLongitude;

    /**
     * 跑腿员当前位置纬度。
     */
    private BigDecimal runnerLatitude;

    /**
     * 跑腿员位置上报时间。
     */
    private LocalDateTime runnerLocationReportTime;

    /**
     * 计划开始时间。
     *
     * 不传时默认当前时间。
     */
    private LocalDateTime plannedStartTime;

    public LocalDateTime effectiveStartTime() {
        return plannedStartTime == null
                ? LocalDateTime.now()
                : plannedStartTime;
    }
}