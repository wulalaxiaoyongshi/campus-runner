package com.campus.runner.modules.dispatch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 重试失败派单任务请求。
 *
 * 对应接口：
 * POST /admin-api/v1/dispatch/tasks/{taskId}/retry
 */
@Data
public class DispatchTaskRetryDTO {

    /**
     * 幂等请求 ID。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64")
    private String requestId;

    /**
     * 重试原因。
     */
    @Size(max = 255, message = "retryReason长度不能超过255")
    private String retryReason;
}