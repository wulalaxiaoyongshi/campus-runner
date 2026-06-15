package com.campus.runner.modules.order.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户确认完成订单响应 VO。
 */
@Data
@Builder
public class ConfirmOrderVO {

    private Long orderId;

    private String orderNo;

    private Long runnerId;

    private BigDecimal orderAmount;

    private BigDecimal platformCommissionAmount;

    private BigDecimal runnerIncomeAmount;

    private Integer orderStatus;

    private String orderStatusText;

    private Integer fundStatus;

    private String fundStatusText;

    private Long walletFlowId;

    private Long platformIncomeId;

    private LocalDateTime completeTime;
}