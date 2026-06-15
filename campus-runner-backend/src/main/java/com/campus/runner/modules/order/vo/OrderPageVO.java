package com.campus.runner.modules.order.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * App 我的订单列表 VO。
 */
@Data
@Builder
public class OrderPageVO {

    private Long orderId;

    private String orderNo;

    private Long userId;

    private Long runnerId;

    private Long categoryId;

    private String categoryCode;

    private String categoryName;

    private String pickupLocationName;

    private String deliveryLocationName;

    private String deliveryAddressDetail;

    private String contactName;

    private String contactPhone;

    private BigDecimal orderAmount;

    private BigDecimal runnerIncomeAmount;

    private Integer orderStatus;

    private String orderStatusText;

    private Integer payStatus;

    private String payStatusText;

    private Integer fundStatus;

    private String fundStatusText;

    private LocalDateTime expectDeliveryTime;

    private LocalDateTime createTime;

    private LocalDateTime payTime;

    private LocalDateTime acceptTime;

    private LocalDateTime completeTime;

    private LocalDateTime cancelTime;
}