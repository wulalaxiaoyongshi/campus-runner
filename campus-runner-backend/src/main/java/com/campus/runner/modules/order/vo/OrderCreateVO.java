package com.campus.runner.modules.order.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 创建订单响应 VO。
 */
@Data
@Builder
public class OrderCreateVO {

    private Long orderId;

    private String orderNo;

    private Long userId;

    private BigDecimal orderAmount;

    private BigDecimal platformCommissionAmount;

    private BigDecimal runnerIncomeAmount;

    private Integer orderStatus;

    private String orderStatusText;

    private Integer payStatus;

    private String payStatusText;

    private LocalDateTime createTime;
}