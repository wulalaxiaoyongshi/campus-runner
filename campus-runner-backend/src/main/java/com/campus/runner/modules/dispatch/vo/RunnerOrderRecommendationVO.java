package com.campus.runner.modules.dispatch.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 跑腿员订单推荐 VO。
 */
@Data
public class RunnerOrderRecommendationVO {

    private Long recommendationId;

    private String recommendationNo;

    private Long runnerId;

    private Long orderId;

    private String orderNo;

    private Long categoryId;

    private String categoryName;

    private String pickupLocationName;

    private String pickupAddressDetail;

    private String deliveryLocationName;

    private String deliveryAddressDetail;

    private BigDecimal orderAmount;

    private BigDecimal runnerIncomeAmount;

    private LocalDateTime expectDeliveryTime;

    private BigDecimal recommendScore;

    private BigDecimal distanceMeters;

    private String reasonText;

    private String modelVersion;

    private Integer recommendStatus;

    private String recommendStatusName;

    private LocalDateTime expireTime;

    private LocalDateTime createTime;
}