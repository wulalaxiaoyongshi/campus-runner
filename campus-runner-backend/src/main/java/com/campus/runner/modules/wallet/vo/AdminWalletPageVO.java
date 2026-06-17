package com.campus.runner.modules.wallet.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 后台钱包账户分页记录。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminWalletPageVO {

    private Long walletId;

    private Long schoolId;

    private Long campusId;

    private String accountNo;

    private Long userId;

    private BigDecimal availableBalance;

    private BigDecimal frozenBalance;

    private BigDecimal totalIncome;

    private BigDecimal totalWithdraw;

    private Integer accountStatus;

    private String accountStatusText;

    /**
     * 后台可以查看 version，
     * 便于排查钱包并发修改情况。
     *
     * 但当前接口仍然不能通过 version 修改钱包。
     */
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}