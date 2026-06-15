package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员强制取消订单请求体。
 *
 * 对应接口：
 * POST /admin-api/v1/orders/{orderId}/force-cancel
 */
@Data
public class AdminForceCancelOrderDTO {

    /**
     * 管理员强制处理幂等请求 ID。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过64位")
    private String requestId;

    /**
     * 是否退款。
     *
     * true：如果订单已支付，则生成模拟退款记录。
     * false：只取消订单，不退款。
     */
    @NotNull(message = "refundFlag 不能为空")
    private Boolean refundFlag;

    /**
     * 强制取消原因。
     */
    @NotBlank(message = "强制取消原因不能为空")
    @Size(max = 255, message = "强制取消原因长度不能超过255位")
    private String cancelReason;
}