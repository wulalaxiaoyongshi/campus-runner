package com.campus.runner.modules.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RunnerOrderPageVO {

    private Long orderId;
    private String orderNo;

    private Long userId;
    private Long runnerId;

    private Long categoryId;
    private String categoryCode;
    private String categoryName;

    private String pickupLocationName;
    private String pickupAddressDetail;
    private String pickupCodeMasked;

    private String deliveryLocationName;
    private String deliveryAddressDetail;

    private String contactName;
    private String contactPhone;

    private String itemDescription;
    private String orderRemark;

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
    private LocalDateTime acceptTime;
    private LocalDateTime pickupTime;
    private LocalDateTime deliveryStartTime;
    private LocalDateTime deliveredTime;
    private LocalDateTime completeTime;
}