package com.campus.runner.modules.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端订单资金记录分页结果。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminOrderFundPageVO {

    private Long fundRecordId;

    private Long schoolId;

    private Long campusId;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private Long runnerId;

    private BigDecimal orderAmount;

    private BigDecimal frozenAmount;

    private BigDecimal runnerIncomeAmount;

    private BigDecimal platformCommissionAmount;

    private BigDecimal commissionRateSnapshot;

    private Integer fundStatus;

    private String fundStatusText;

    private LocalDateTime freezeTime;

    private LocalDateTime settleTime;

    private LocalDateTime refundTime;

    private LocalDateTime closeTime;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}