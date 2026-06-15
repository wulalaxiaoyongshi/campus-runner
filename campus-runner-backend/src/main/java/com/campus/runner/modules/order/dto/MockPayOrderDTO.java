package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * App 模拟支付订单请求体。
 *
 * 对应接口：
 * POST /app-api/v1/orders/{orderId}/mock-pay
 */
@Data
public class MockPayOrderDTO {

    /**
     * 支付幂等请求 ID。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过64位")
    private String requestId;
}