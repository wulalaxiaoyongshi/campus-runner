package com.campus.runner.modules.admin.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.IdResponse;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.admin.dto.AdminCreateRequest;
import com.campus.runner.modules.admin.dto.AdminPageQueryDTO;
import com.campus.runner.modules.admin.dto.AdminRoleUpdateRequest;
import com.campus.runner.modules.admin.dto.AdminStatusUpdateRequest;
import com.campus.runner.modules.admin.dto.RoleCreateRequest;
import com.campus.runner.modules.admin.dto.RolePermissionUpdateRequest;
import com.campus.runner.modules.admin.service.AdminRbacService;
import com.campus.runner.modules.admin.vo.AdminVO;
import com.campus.runner.modules.admin.vo.PermissionTreeVO;
import com.campus.runner.modules.admin.vo.RoleVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Admin RBAC 控制器。
 *
 * 模块：
 * 管理端管理员、角色、权限。
 *
 * 作用：
 * 1. 提供管理员分页、新增管理员、修改管理员状态、分配管理员角色接口。
 * 2. 提供角色列表、新增角色接口。
 * 3. 提供权限树、分配角色权限接口。
 */
@Validated
@RestController
@RequestMapping("/admin-api/v1")
@RequiredArgsConstructor
public class AdminRbacController {

    private final AdminRbacService adminRbacService;

    /**
     * 管理员分页查询。
     *
     * 接口：
     * GET /admin-api/v1/admins
     *
     * 权限标识：
     * admin:list
     *
     * @param queryDTO 查询条件
     * @return 管理员分页数据
     */
    @GetMapping("/admins")
    public Result<PageResult<AdminVO>> pageAdmins(@Valid AdminPageQueryDTO queryDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ADMIN_LIST);

        return Result.success(adminRbacService.pageAdmins(queryDTO));
    }

    /**
     * 新增管理员。
     *
     * 接口：
     * POST /admin-api/v1/admins
     *
     * 权限标识：
     * admin:create
     *
     * @param request 新增管理员请求
     * @return 新管理员 ID
     */
    @PostMapping("/admins")
    public Result<IdResponse> createAdmin(@Valid @RequestBody AdminCreateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ADMIN_CREATE);

        return Result.success(adminRbacService.createAdmin(request));
    }

    /**
     * 修改管理员状态。
     *
     * 接口：
     * PATCH /admin-api/v1/admins/{adminId}/status
     *
     * 权限标识：
     * admin:status
     *
     * @param adminId 管理员 ID
     * @param request 状态修改请求
     * @return true 表示修改成功
     */
    @PatchMapping("/admins/{adminId}/status")
    public Result<Boolean> updateAdminStatus(@PathVariable @Positive(message = "管理员ID必须大于0") Long adminId,
                                             @Valid @RequestBody AdminStatusUpdateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ADMIN_STATUS);

        return Result.success(adminRbacService.updateAdminStatus(adminId, request));
    }

    /**
     * 给管理员分配角色。
     *
     * 接口：
     * PUT /admin-api/v1/admins/{adminId}/roles
     *
     * 权限标识：
     * admin:role:update
     *
     * @param adminId 管理员 ID
     * @param request 角色分配请求
     * @return true 表示分配成功
     */
    @PutMapping("/admins/{adminId}/roles")
    public Result<Boolean> updateAdminRoles(@PathVariable @Positive(message = "管理员ID必须大于0") Long adminId,
                                            @Valid @RequestBody AdminRoleUpdateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ADMIN_ROLE_UPDATE);

        return Result.success(adminRbacService.updateAdminRoles(adminId, request));
    }

    /**
     * 查询角色列表。
     *
     * 接口：
     * GET /admin-api/v1/roles
     *
     * 权限标识：
     * role:list
     *
     * @return 角色列表
     */
    @GetMapping("/roles")
    public Result<List<RoleVO>> listRoles() {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ROLE_LIST);

        return Result.success(adminRbacService.listRoles());
    }

    /**
     * 新增角色。
     *
     * 接口：
     * POST /admin-api/v1/roles
     *
     * 权限标识：
     * role:create
     *
     * @param request 新增角色请求
     * @return 新角色 ID
     */
    @PostMapping("/roles")
    public Result<IdResponse> createRole(@Valid @RequestBody RoleCreateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ROLE_CREATE);

        return Result.success(adminRbacService.createRole(request));
    }

    /**
     * 查询权限树。
     *
     * 接口：
     * GET /admin-api/v1/permissions/tree
     *
     * 权限标识：
     * permission:list
     *
     * @return 权限树
     */
    @GetMapping("/permissions/tree")
    public Result<List<PermissionTreeVO>> listPermissionTree() {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.PERMISSION_LIST);

        return Result.success(adminRbacService.listPermissionTree());
    }

    /**
     * 给角色分配权限。
     *
     * 接口：
     * PUT /admin-api/v1/roles/{roleId}/permissions
     *
     * 权限标识：
     * role:permission:update
     *
     * @param roleId 角色 ID
     * @param request 权限分配请求
     * @return true 表示分配成功
     */
    @PutMapping("/roles/{roleId}/permissions")
    public Result<Boolean> updateRolePermissions(@PathVariable @Positive(message = "角色ID必须大于0") Long roleId,
                                                 @Valid @RequestBody RolePermissionUpdateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ROLE_PERMISSION_UPDATE);

        return Result.success(adminRbacService.updateRolePermissions(roleId, request));
    }
}