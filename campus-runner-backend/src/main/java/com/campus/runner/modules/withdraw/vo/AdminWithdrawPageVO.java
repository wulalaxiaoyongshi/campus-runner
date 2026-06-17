package com.campus.runner.modules.withdraw.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端提现分页记录。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminWithdrawPageVO {

    private Long withdrawId;

    private Long schoolId;

    private Long campusId;

    private String withdrawNo;

    private Long userId;

    private Long walletId;

    private BigDecimal withdrawAmount;

    private BigDecimal withdrawFee;

    private BigDecimal actualArrivalAmount;

    private Integer withdrawAccountType;

    private String withdrawAccountTypeText;

    private String accountName;

    private String accountNoMasked;

    private Integer withdrawStatus;

    private String withdrawStatusText;

    private Long auditUser;

    private LocalDateTime auditTime;

    private LocalDateTime completeTime;

    private LocalDateTime createTime;
}