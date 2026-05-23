package com.campus.runner.modules.admin.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 权限树 VO。
 *
 * 对应接口文档中的 PermissionTreeVO。
 */
@Data
public class PermissionTreeVO {

    /**
     * 权限 ID。
     */
    private Long permissionId;

    /**
     * 权限编码。
     */
    private String permissionCode;

    /**
     * 权限名称。
     */
    private String permissionName;

    /**
     * 权限类型。
     *
     * 1 菜单。
     * 2 按钮。
     * 3 接口。
     */
    private Integer permissionType;

    /**
     * 子权限列表。
     */
    private List<PermissionTreeVO> children = new ArrayList<>();
}