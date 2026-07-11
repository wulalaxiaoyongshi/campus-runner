package com.campus.runner.modules.dispatch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 人工分派订单给跑腿员请求。
 *
 * 对应接口：
 * POST /admin-api/v1/dispatch/orders/{orderId}/manual-assign
 */
@Data
public class DispatchManualAssignDTO {

    /**
     * 幂等请求 ID。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64")
    private String requestId;

    /**
     * 目标跑腿员用户 ID。
     */
    @NotNull(message = "runnerId不能为空")
    private Long runnerId;

    /**
     * 分派原因。
     */
    @Size(max = 255, message = "assignReason长度不能超过255")
    private String assignReason;
}