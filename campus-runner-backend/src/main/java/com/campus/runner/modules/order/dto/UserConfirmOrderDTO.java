package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * App 用户确认完成订单请求体。
 *
 * 对应接口：
 * POST /app-api/v1/orders/{orderId}/confirm
 */
@Data
public class UserConfirmOrderDTO {

    /**
     * 确认完成幂等请求 ID。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过64位")
    private String requestId;

    /**
     * 确认备注，可为空。
     */
    @Size(max = 255, message = "确认备注长度不能超过255位")
    private String confirmRemark;
}