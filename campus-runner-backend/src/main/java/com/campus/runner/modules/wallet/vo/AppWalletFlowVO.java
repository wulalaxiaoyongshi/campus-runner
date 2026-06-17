package com.campus.runner.modules.wallet.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 小程序端钱包流水响应。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppWalletFlowVO {

    private Long flowId;

    private String flowNo;

    private Long relatedOrderId;

    private String relatedOrderNo;

    private Long relatedWithdrawId;

    private String bizNo;

    private Integer flowType;

    private String flowTypeText;

    private Integer direction;

    private String directionText;

    private BigDecimal amount;

    /**
     * 流水发生前的可用余额。
     */
    private BigDecimal availableBefore;

    /**
     * 流水发生后的可用余额。
     */
    private BigDecimal availableAfter;

    /**
     * 流水发生前的冻结余额。
     */
    private BigDecimal frozenBefore;

    /**
     * 流水发生后的冻结余额。
     */
    private BigDecimal frozenAfter;

    private Integer flowStatus;

    private String flowStatusText;

    private String remark;

    private LocalDateTime createTime;
}