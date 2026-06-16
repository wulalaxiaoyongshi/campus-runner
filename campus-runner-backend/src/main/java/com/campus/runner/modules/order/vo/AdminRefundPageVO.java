package com.campus.runner.modules.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端退款流水分页记录。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminRefundPageVO {

    private Long refundId;

    private Long schoolId;

    private Long campusId;

    private String refundNo;

    private String outRefundNo;

    private Long orderId;

    private String orderNo;

    private Long paymentId;

    private String payNo;

    private Long userId;

    private Integer refundChannel;

    private String refundChannelText;

    private BigDecimal refundAmount;

    private Integer refundStatus;

    private String refundStatusText;

    private String refundReason;

    private String requestId;

    private String transactionRefundId;

    private Integer notifyStatus;

    private Integer notifyCount;

    private LocalDateTime lastNotifyTime;

    private LocalDateTime refundTime;

    private LocalDateTime createTime;
}