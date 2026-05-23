package com.campus.runner.modules.admin.vo;

import lombok.Data;

/**
 * 角色 VO。
 *
 * 对应接口文档中的 RoleVO。
 */
@Data
public class RoleVO {

    /**
     * 角色 ID。
     */
    private Long roleId;

    /**
     * 角色编码。
     */
    private String roleCode;

    /**
     * 角色名称。
     */
    private String roleName;

    /**
     * 角色状态。
     *
     * 0 表示禁用。
     * 1 表示启用。
     */
    private Integer roleStatus;
}