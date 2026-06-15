package com.campus.runner.modules.order.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 取消订单响应 VO。
 */
@Data
@Builder
public class CancelOrderVO {

    private Long orderId;

    private String orderNo;

    private Long cancelRequestId;

    private String cancelNo;

    private Integer orderStatus;

    private String orderStatusText;

    private Integer payStatus;

    private String payStatusText;

    private Integer fundStatus;

    private String fundStatusText;

    private Boolean refunded;

    private Long refundId;

    private String refundNo;

    private BigDecimal refundAmount;

    private LocalDateTime cancelTime;
}