package com.campus.runner.modules.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增角色请求对象。
 *
 * 对应接口：
 * POST /admin-api/v1/roles
 *
 * 业务含义：
 * 创建后台管理端角色。
 */
@Data
public class RoleCreateRequest {

    /**
     * 角色编码。
     *
     * 示例：
     * ORDER_ADMIN
     *
     * 规则：
     * 只能包含大写字母、数字、下划线。
     */
    @NotBlank(message = "角色编码不能为空")
    @Size(min = 2, max = 64, message = "角色编码长度必须在 2 到 64 之间")
    @Pattern(regexp = "^[A-Z0-9_]{2,64}$", message = "角色编码只能包含大写字母、数字、下划线")
    private String roleCode;

    /**
     * 角色名称。
     */
    @NotBlank(message = "角色名称不能为空")
    @Size(min = 2, max = 64, message = "角色名称长度必须在 2 到 64 之间")
    private String roleName;

    /**
     * 角色状态。
     *
     * 0 表示禁用。
     * 1 表示启用。
     *
     * 不传时 Service 默认设置为 1。
     */
    @Min(value = 0, message = "角色状态只能是 0 或 1")
    @Max(value = 1, message = "角色状态只能是 0 或 1")
    private Integer roleStatus;

    /**
     * 排序号。
     *
     * 不传时 Service 默认设置为 0。
     */
    @Min(value = 0, message = "排序号不能小于 0")
    private Integer sortNo;

    /**
     * 备注。
     */
    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;
}