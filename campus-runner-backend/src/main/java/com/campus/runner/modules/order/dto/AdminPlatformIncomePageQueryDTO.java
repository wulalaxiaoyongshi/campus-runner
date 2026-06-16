package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理端平台收入流水分页查询参数。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminPlatformIncomePageQueryDTO
        extends AdminFinancePageQueryDTO {

    /**
     * 平台收入流水号。
     */
    @Size(max = 64, message = "平台收入流水号不能超过64位")
    private String incomeNo;

    /**
     * 订单编号。
     */
    @Size(max = 64, message = "订单编号不能超过64位")
    private String orderNo;

    /**
     * 下单用户 ID。
     */
    private Long userId;

    /**
     * 跑腿员用户 ID。
     */
    private Long runnerId;

    /**
     * 收入状态：
     * 1 已入账
     * 2 已冲正
     */
    private Integer incomeStatus;
}