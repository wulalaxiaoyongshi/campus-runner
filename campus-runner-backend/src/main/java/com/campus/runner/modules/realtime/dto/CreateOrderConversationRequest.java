package com.campus.runner.modules.realtime.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建或获取订单会话请求。
 *
 * POST /app-api/v1/orders/{orderId}/conversation
 */
@Data
public class CreateOrderConversationRequest {

    /**
     * 可选幂等请求 ID。
     *
     * 没传时后端可以按 orderId + 当前用户兜底。
     */
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;
}