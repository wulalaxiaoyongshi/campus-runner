package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员关闭订单请求体。
 *
 * 对应接口：
 * POST /admin-api/v1/orders/{orderId}/close
 */
@Data
public class AdminCloseOrderDTO {

    /**
     * 管理员强制处理幂等请求 ID。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过64位")
    private String requestId;

    /**
     * 关闭原因。
     */
    @NotBlank(message = "关闭原因不能为空")
    @Size(max = 255, message = "关闭原因长度不能超过255位")
    private String closeReason;
}