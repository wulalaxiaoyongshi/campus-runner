package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理端订单资金记录分页查询参数。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminOrderFundPageQueryDTO
        extends AdminFinancePageQueryDTO {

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
     * 资金状态：
     * 1 已冻结
     * 2 已结算
     * 3 已退款
     * 4 已关闭
     */
    private Integer fundStatus;
}