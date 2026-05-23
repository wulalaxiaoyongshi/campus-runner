package com.campus.runner.modules.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改管理员状态请求对象。
 *
 * 对应接口：
 * PATCH /admin-api/v1/admins/{adminId}/status
 *
 * 业务含义：
 * 1. 启用或禁用后台管理员账号。
 * 2. 必须填写操作原因，方便后续审计。
 */
@Data
public class AdminStatusUpdateRequest {

    /**
     * 管理员状态。
     *
     * 0 表示禁用。
     * 1 表示正常。
     */
    @NotNull(message = "管理员状态不能为空")
    @Min(value = 0, message = "管理员状态只能是 0 或 1")
    @Max(value = 1, message = "管理员状态只能是 0 或 1")
    private Integer adminStatus;

    /**
     * 状态变更原因。
     */
    @NotBlank(message = "状态变更原因不能为空")
    @Size(max = 255, message = "状态变更原因不能超过 255 个字符")
    private String reason;
}