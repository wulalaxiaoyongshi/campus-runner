package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理端退款流水分页查询参数。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminRefundPageQueryDTO
        extends AdminFinancePageQueryDTO {

    /**
     * 平台退款流水号。
     */
    @Size(max = 64, message = "退款流水号不能超过64位")
    private String refundNo;

    /**
     * 商户退款单号。
     */
    @Size(max = 64, message = "商户退款单号不能超过64位")
    private String outRefundNo;

    /**
     * 订单编号。
     */
    @Size(max = 64, message = "订单编号不能超过64位")
    private String orderNo;

    /**
     * 退款用户 ID。
     */
    private Long userId;

    /**
     * 退款渠道：
     * 1 模拟退款
     * 2 微信退款
     */
    private Integer refundChannel;

    /**
     * 退款状态：
     * 0 处理中
     * 1 退款成功
     * 2 退款失败
     */
    private Integer refundStatus;
}