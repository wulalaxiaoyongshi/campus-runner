package com.campus.runner.modules.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理员处理订单取消申请响应。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminCancelRequestHandleVO {

    private Long cancelRequestId;

    private String cancelNo;

    private Long orderId;

    private String orderNo;

    private String handleAction;

    private Integer cancelStatus;

    private String cancelStatusText;

    /**
     * 驳回时恢复到的订单状态。
     *
     * 同意时等于已取消状态。
     */
    private Integer orderStatus;

    private String orderStatusText;

    private Integer payStatus;

    private String payStatusText;

    private Integer fundStatus;

    private String fundStatusText;

    /**
     * 是否发生退款。
     */
    private Boolean refunded;

    private Long refundId;

    private String refundNo;

    private BigDecimal refundAmount;

    private Long handleUser;

    private LocalDateTime handleTime;

    private String handleResult;
}