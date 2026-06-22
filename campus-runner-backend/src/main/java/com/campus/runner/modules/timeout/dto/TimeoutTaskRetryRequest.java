package com.campus.runner.modules.timeout.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 重试订单超时任务请求。
 *
 * 对应接口：
 * POST /admin-api/v1/order-timeout-tasks/{taskId}/retry
 */
@Data
public class TimeoutTaskRetryRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @Size(max = 500, message = "重试备注长度不能超过500位")
    private String remark;
}