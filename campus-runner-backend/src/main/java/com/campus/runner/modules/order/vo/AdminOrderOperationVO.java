package com.campus.runner.modules.order.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 后台订单操作响应 VO。
 *
 * 用于：
 * 1. 管理员介入订单
 * 2. 管理员强制取消订单
 * 3. 管理员强制完成订单
 * 4. 管理员关闭订单
 */
@Data
@Builder
public class AdminOrderOperationVO {

    private Long orderId;

    private String orderNo;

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

    private Long walletFlowId;

    private Long platformIncomeId;

    private LocalDateTime operationTime;

    private String operationDesc;
}