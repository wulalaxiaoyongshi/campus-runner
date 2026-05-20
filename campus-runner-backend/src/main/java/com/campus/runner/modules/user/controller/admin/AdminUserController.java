package com.campus.runner.modules.user.controller.admin;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.user.dto.AdminUserPageQueryDTO;
import com.campus.runner.modules.user.dto.AdminUserStatusUpdateDTO;
import com.campus.runner.modules.user.service.AdminUserService;
import com.campus.runner.modules.user.vo.AdminUserDetailVO;
import com.campus.runner.modules.user.vo.AdminUserPageVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 后台用户管理接口。
 *
 * 接口前缀：
 * /admin-api/v1/users
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/users")
public class AdminUserController {

    private final AdminUserService adminUserService;

    /**
     * 用户分页查询。
     *
     * 请求方式：
     * GET /admin-api/v1/users
     *
     * 权限：
     * user:list
     */
    @GetMapping
    public Result<PageResult<AdminUserPageVO>> pageUsers(@Valid AdminUserPageQueryDTO queryDTO) {
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.USER_LIST);
        return Result.success(adminUserService.pageUsers(queryDTO));
    }

    /**
     * 查询用户详情。
     *
     * 请求方式：
     * GET /admin-api/v1/users/{userId}
     *
     * 权限：
     * user:detail
     */
    @GetMapping("/{userId}")
    public Result<AdminUserDetailVO> getUserDetail(@PathVariable Long userId) {
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.USER_DETAIL);
        return Result.success(adminUserService.getUserDetail(userId));
    }

    /**
     * 修改用户状态。
     *
     * 请求方式：
     * PATCH /admin-api/v1/users/{userId}/status
     *
     * 权限：
     * user:disable
     */
    @PatchMapping("/{userId}/status")
    public Result<AdminUserDetailVO> updateUserStatus(@PathVariable Long userId,
                                                      @Valid @RequestBody AdminUserStatusUpdateDTO updateDTO) {
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.USER_DISABLE);
        return Result.success(adminUserService.updateUserStatus(userId, updateDTO));
    }
}