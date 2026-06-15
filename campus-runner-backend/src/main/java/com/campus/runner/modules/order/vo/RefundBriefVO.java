package com.campus.runner.modules.order.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款简要信息 VO。
 */
@Data
@Builder
public class RefundBriefVO {

    private Long refundId;

    private String refundNo;

    private String outRefundNo;

    private Integer refundChannel;

    private String refundChannelText;

    private BigDecimal refundAmount;

    private Integer refundStatus;

    private String refundStatusText;

    private String refundReason;

    private LocalDateTime refundTime;

    private LocalDateTime createTime;
}