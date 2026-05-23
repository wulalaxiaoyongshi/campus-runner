package com.campus.runner.modules.admin.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.List;

/**
 * 给管理员分配角色请求对象。
 *
 * 对应接口：
 * PUT /admin-api/v1/admins/{adminId}/roles
 *
 * 业务含义：
 * 1. 用新的 roleIds 覆盖管理员原有角色。
 * 2. 删除旧绑定和新增新绑定必须在同一事务内完成。
 */
@Data
public class AdminRoleUpdateRequest {

    /**
     * 角色 ID 列表。
     *
     * 接口文档要求：
     * 1. roleIds 必填。
     * 2. 至少选择一个角色。
     */
    @NotEmpty(message = "至少选择一个角色")
    private List<@NotNull(message = "角色ID不能为空") @Positive(message = "角色ID必须大于0") Long> roleIds;
}