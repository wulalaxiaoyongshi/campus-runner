package com.campus.runner.modules.dispatch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 启动订单自动派单请求。
 *
 * 对应接口：
 * POST /admin-api/v1/dispatch/orders/{orderId}/auto-dispatch
 */
@Data
public class DispatchAutoStartDTO {

    /**
     * 幂等请求 ID。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64")
    private String requestId;

    /**
     * 操作备注。
     */
    @Size(max = 255, message = "remark长度不能超过255")
    private String remark;
}