package com.campus.runner.modules.wallet.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 小程序端钱包账户响应。
 *
 * 不向小程序返回钱包 version，
 * 前端不能参与余额计算和并发控制。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppWalletVO {

    /**
     * 钱包 ID。
     */
    private Long walletId;

    /**
     * 钱包账户编号。
     */
    private String accountNo;

    /**
     * 钱包所属用户 ID。
     */
    private Long userId;

    /**
     * 可用余额。
     */
    private BigDecimal availableBalance;

    /**
     * 冻结余额。
     */
    private BigDecimal frozenBalance;

    /**
     * 累计收入。
     */
    private BigDecimal totalIncome;

    /**
     * 累计提现成功金额。
     */
    private BigDecimal totalWithdraw;

    /**
     * 钱包账户状态。
     */
    private Integer accountStatus;

    /**
     * 钱包账户状态文本。
     */
    private String accountStatusText;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}