package com.campus.runner.modules.order.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 模拟支付响应 VO。
 */
@Data
@Builder
public class MockPayVO {

    private Long orderId;

    private String orderNo;

    private Long paymentId;

    private String payNo;

    private BigDecimal payAmount;

    private Integer orderStatus;

    private String orderStatusText;

    private Integer payStatus;

    private String payStatusText;

    private Integer fundStatus;

    private String fundStatusText;

    private LocalDateTime payTime;
}