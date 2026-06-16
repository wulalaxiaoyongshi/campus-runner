package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理端支付流水分页查询参数。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminPaymentPageQueryDTO
        extends AdminFinancePageQueryDTO {

    /**
     * 平台支付流水号。
     */
    @Size(max = 64, message = "支付流水号不能超过64位")
    private String payNo;

    /**
     * 商户订单号。
     */
    @Size(max = 64, message = "商户订单号不能超过64位")
    private String outTradeNo;

    /**
     * 订单编号。
     */
    @Size(max = 64, message = "订单编号不能超过64位")
    private String orderNo;

    /**
     * 支付用户 ID。
     */
    private Long userId;

    /**
     * 支付渠道：
     * 1 模拟支付
     * 2 微信支付
     */
    private Integer payChannel;

    /**
     * 支付状态：
     * 0 待支付
     * 1 支付成功
     * 2 支付失败
     * 3 支付关闭
     */
    private Integer payStatus;
}