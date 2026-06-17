package com.campus.runner.modules.withdraw.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端提现详情。
 *
 * 注意：
 * 不返回 accountNoEncrypted。
 * 完整账号查看应单独设计高权限接口并记录审计日志。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminWithdrawDetailVO {

    private Long withdrawId;

    private Long schoolId;

    private Long campusId;

    private String withdrawNo;

    private String requestId;

    private Long userId;

    private Long walletId;

    private BigDecimal withdrawAmount;

    private BigDecimal withdrawFee;

    private BigDecimal actualArrivalAmount;

    private Integer withdrawAccountType;

    private String withdrawAccountTypeText;

    private String accountName;

    private String accountNoMasked;

    private String transferNo;

    private String thirdTransferId;

    private Integer withdrawStatus;

    private String withdrawStatusText;

    private String rejectReason;

    private String failReason;

    private Long auditUser;

    private LocalDateTime auditTime;

    private LocalDateTime completeTime;

    private String remark;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}