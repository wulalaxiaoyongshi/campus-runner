package com.campus.runner.modules.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端平台收入分页记录。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminPlatformIncomePageVO {

    private Long platformIncomeId;

    private Long schoolId;

    private Long campusId;

    private String incomeNo;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private Long runnerId;

    private BigDecimal orderAmount;

    private BigDecimal commissionRate;

    private BigDecimal incomeAmount;

    private Integer incomeStatus;

    private String incomeStatusText;

    private LocalDateTime incomeTime;

    private String remark;

    private LocalDateTime createTime;
}