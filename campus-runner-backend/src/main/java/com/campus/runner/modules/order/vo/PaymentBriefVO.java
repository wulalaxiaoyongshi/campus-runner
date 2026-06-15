package com.campus.runner.modules.order.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付简要信息 VO。
 */
@Data
@Builder
public class PaymentBriefVO {

    private Long paymentId;

    private String payNo;

    private String outTradeNo;

    private Integer payChannel;

    private String payChannelText;

    private BigDecimal payAmount;

    private Integer payStatus;

    private String payStatusText;

    private LocalDateTime payTime;

    private LocalDateTime createTime;
}