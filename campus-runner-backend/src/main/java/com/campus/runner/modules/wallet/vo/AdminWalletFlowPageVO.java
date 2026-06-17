package com.campus.runner.modules.wallet.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 后台钱包流水分页记录。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminWalletFlowPageVO {

    private Long flowId;

    private Long schoolId;

    private Long campusId;

    private String flowNo;

    private Long walletId;

    private Long userId;

    private Long relatedOrderId;

    private String relatedOrderNo;

    private Long relatedWithdrawId;

    private String bizNo;

    private String idempotentKey;

    private Integer flowType;

    private String flowTypeText;

    private Integer direction;

    private String directionText;

    private BigDecimal amount;

    private BigDecimal availableBefore;

    private BigDecimal availableAfter;

    private BigDecimal frozenBefore;

    private BigDecimal frozenAfter;

    private Integer flowStatus;

    private String flowStatusText;

    private String remark;

    private LocalDateTime createTime;
}