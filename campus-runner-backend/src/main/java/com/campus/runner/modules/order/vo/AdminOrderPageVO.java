package com.campus.runner.modules.order.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 后台订单分页列表 VO。
 */
@Data
@Builder
public class AdminOrderPageVO {

    private Long orderId;

    private String orderNo;

    private Long schoolId;

    private Long campusId;

    private Long userId;

    private Long runnerId;

    private Long categoryId;

    private String categoryCode;

    private String categoryName;

    private String pickupLocationName;

    private String deliveryLocationName;

    private String contactName;

    private String contactPhone;

    private BigDecimal orderAmount;

    private BigDecimal platformCommissionAmount;

    private BigDecimal runnerIncomeAmount;

    private Integer orderStatus;

    private String orderStatusText;

    private Integer payStatus;

    private String payStatusText;

    private Integer fundStatus;

    private String fundStatusText;

    private LocalDateTime createTime;

    private LocalDateTime payTime;

    private LocalDateTime acceptTime;

    private LocalDateTime completeTime;

    private LocalDateTime cancelTime;
}