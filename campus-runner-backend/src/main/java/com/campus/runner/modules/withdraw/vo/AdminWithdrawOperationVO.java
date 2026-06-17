package com.campus.runner.modules.withdraw.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理员提现审核操作结果。
 *
 * 该对象会写入幂等记录 response_body，
 * 因此必须保留无参构造器。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminWithdrawOperationVO {

    private Long withdrawId;

    private String withdrawNo;

    private Long userId;

    private Long walletId;

    private Long walletFlowId;

    private BigDecimal withdrawAmount;

    private Integer withdrawStatus;

    private String withdrawStatusText;

    private String transferNo;

    private String rejectReason;

    private Long auditUser;

    private LocalDateTime auditTime;

    private LocalDateTime completeTime;
}