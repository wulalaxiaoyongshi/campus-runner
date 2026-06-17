package com.campus.runner.modules.withdraw.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 小程序端提现记录响应。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppWithdrawVO {

    private Long withdrawId;

    private String withdrawNo;

    private Long userId;

    private BigDecimal withdrawAmount;

    private BigDecimal withdrawFee;

    private BigDecimal actualArrivalAmount;

    private Integer withdrawAccountType;

    private String withdrawAccountTypeText;

    private String accountName;

    private String accountNoMasked;

    private Integer withdrawStatus;

    private String withdrawStatusText;

    private String rejectReason;

    private String failReason;

    private LocalDateTime auditTime;

    private LocalDateTime completeTime;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}