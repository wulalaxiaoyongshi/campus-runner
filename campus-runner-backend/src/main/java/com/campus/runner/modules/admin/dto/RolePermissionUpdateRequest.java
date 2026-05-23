package com.campus.runner.modules.admin.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.List;

/**
 * 给角色分配权限请求对象。
 *
 * 对应接口：
 * PUT /admin-api/v1/roles/{roleId}/permissions
 *
 * 业务含义：
 * 1. 用新的 permissionIds 覆盖角色原有权限。
 * 2. permissionIds 允许为空数组，表示清空该角色权限。
 */
@Data
public class RolePermissionUpdateRequest {

    /**
     * 权限 ID 列表。
     *
     * 接口文档要求：
     * 1. permissionIds 必填。
     * 2. 允许空数组。
     */
    @NotNull(message = "权限ID列表不能为空")
    private List<@Positive(message = "权限ID必须大于0") Long> permissionIds;
}