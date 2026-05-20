package com.campus.runner.modules.auth.controller.admin;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.auth.service.AdminPermissionQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端权限缓存接口。
 *
 * 业务作用：
 * 1. 管理员角色变更后，清理权限缓存。
 * 2. 角色权限关系变更后，清理权限缓存。
 * 3. 权限被禁用或启用后，清理权限缓存。
 *
 * 企业级注意：
 * 1. 该接口属于高危接口。
 * 2. 必须要求登录。
 * 3. 必须要求 permission:cache:clear 权限。
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/auth/permissions")
public class AdminPermissionController {

    private final AdminPermissionQueryService adminPermissionQueryService;

    /**
     * 清理指定管理员权限缓存。
     *
     * 请求方式：
     * DELETE /admin-api/v1/auth/permissions/cache/{adminUserId}
     *
     * 权限要求：
     * permission:cache:clear
     *
     * @param adminUserId 管理员用户 ID
     * @return true 表示清理成功
     */
    @DeleteMapping("/cache/{adminUserId}")
    public Result<Boolean> clearCache(@PathVariable Long adminUserId) {
        /*
         * 权限校验：
         * 只有拥有 permission:cache:clear 权限的管理员才能清理缓存。
         *
         * 超级管理员拥有 * 权限，因此也可以通过。
         */
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.PERMISSION_CACHE_CLEAR);

        adminPermissionQueryService.clearPermissionCache(adminUserId);

        return Result.success(true);
    }
}