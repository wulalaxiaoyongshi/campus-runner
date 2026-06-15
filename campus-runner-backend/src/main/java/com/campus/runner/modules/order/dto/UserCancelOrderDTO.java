package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * App 用户取消订单请求体。
 *
 * 对应接口：
 * POST /app-api/v1/orders/{orderId}/cancel
 */
@Data
public class UserCancelOrderDTO {

    /**
     * 取消订单幂等请求 ID。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过64位")
    private String requestId;

    /**
     * 取消原因类型：
     * 0其他，1不需要了，2信息填写错误，3等待太久，4跑腿员无法配送，5异常情况。
     */
    @NotNull(message = "取消原因类型不能为空")
    private Integer cancelReasonType;

    /**
     * 取消原因。
     */
    @NotBlank(message = "取消原因不能为空")
    @Size(max = 500, message = "取消原因长度不能超过500位")
    private String cancelReason;
}