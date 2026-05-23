package com.campus.runner.modules.admin.service;

import com.campus.runner.common.result.IdResponse;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.dto.AdminCreateRequest;
import com.campus.runner.modules.admin.dto.AdminPageQueryDTO;
import com.campus.runner.modules.admin.dto.AdminRoleUpdateRequest;
import com.campus.runner.modules.admin.dto.AdminStatusUpdateRequest;
import com.campus.runner.modules.admin.dto.RoleCreateRequest;
import com.campus.runner.modules.admin.dto.RolePermissionUpdateRequest;
import com.campus.runner.modules.admin.vo.AdminVO;
import com.campus.runner.modules.admin.vo.PermissionTreeVO;
import com.campus.runner.modules.admin.vo.RoleVO;

import java.util.List;

/**
 * Admin RBAC 业务接口。
 *
 * 作用：
 * 1. 提供后台管理员、角色、权限相关业务能力。
 * 2. 对应接口文档中的 AdminRBAC 模块。
 * 3. Controller 只依赖 Service，不直接操作 Mapper。
 */
public interface AdminRbacService {

    /**
     * 管理员分页查询。
     *
     * 对应接口：
     * GET /admin-api/v1/admins
     *
     * 权限标识：
     * admin:list
     *
     * @param queryDTO 查询条件
     * @return 管理员分页结果
     */
    PageResult<AdminVO> pageAdmins(AdminPageQueryDTO queryDTO);

    /**
     * 新增管理员。
     *
     * 对应接口：
     * POST /admin-api/v1/admins
     *
     * 权限标识：
     * admin:create
     *
     * 事务要求：
     * 创建管理员和绑定角色必须在同一事务内完成。
     *
     * @param request 新增管理员请求
     * @return 新管理员 ID
     */
    IdResponse createAdmin(AdminCreateRequest request);

    /**
     * 修改管理员状态。
     *
     * 对应接口：
     * PATCH /admin-api/v1/admins/{adminId}/status
     *
     * 权限标识：
     * admin:status
     *
     * @param adminId 管理员 ID
     * @param request 状态修改请求
     * @return true 表示修改成功
     */
    Boolean updateAdminStatus(Long adminId, AdminStatusUpdateRequest request);

    /**
     * 给管理员分配角色。
     *
     * 对应接口：
     * PUT /admin-api/v1/admins/{adminId}/roles
     *
     * 权限标识：
     * admin:role:update
     *
     * 事务要求：
     * 删除旧绑定和新增新绑定必须在同一事务内完成。
     *
     * @param adminId 管理员 ID
     * @param request 角色分配请求
     * @return true 表示分配成功
     */
    Boolean updateAdminRoles(Long adminId, AdminRoleUpdateRequest request);

    /**
     * 查询角色列表。
     *
     * 对应接口：
     * GET /admin-api/v1/roles
     *
     * 权限标识：
     * role:list
     *
     * @return 角色列表
     */
    List<RoleVO> listRoles();

    /**
     * 新增角色。
     *
     * 对应接口：
     * POST /admin-api/v1/roles
     *
     * 权限标识：
     * role:create
     *
     * @param request 新增角色请求
     * @return 新角色 ID
     */
    IdResponse createRole(RoleCreateRequest request);

    /**
     * 查询权限树。
     *
     * 对应接口：
     * GET /admin-api/v1/permissions/tree
     *
     * 权限标识：
     * permission:list
     *
     * @return 权限树
     */
    List<PermissionTreeVO> listPermissionTree();

    /**
     * 给角色分配权限。
     *
     * 对应接口：
     * PUT /admin-api/v1/roles/{roleId}/permissions
     *
     * 权限标识：
     * role:permission:update
     *
     * 事务要求：
     * 删除旧权限绑定和新增新权限绑定必须在同一事务内完成。
     *
     * @param roleId 角色 ID
     * @param request 权限分配请求
     * @return true 表示分配成功
     */
    Boolean updateRolePermissions(Long roleId, RolePermissionUpdateRequest request);
}