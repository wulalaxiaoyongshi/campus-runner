package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员强制完成订单请求体。
 *
 * 对应接口：
 * POST /admin-api/v1/orders/{orderId}/force-complete
 */
@Data
public class AdminForceCompleteOrderDTO {

    /**
     * 管理员强制处理幂等请求 ID。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过64位")
    private String requestId;

    /**
     * 强制完成原因。
     */
    @NotBlank(message = "强制完成原因不能为空")
    @Size(max = 255, message = "强制完成原因长度不能超过255位")
    private String completeReason;
}