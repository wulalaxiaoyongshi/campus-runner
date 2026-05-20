package com.campus.runner.modules.auth.controller.admin;

import com.campus.runner.common.result.Result;
import com.campus.runner.modules.auth.dto.AdminLoginDTO;
import com.campus.runner.modules.auth.service.AdminAuthService;
import com.campus.runner.modules.auth.vo.AdminCurrentUserVO;
import com.campus.runner.modules.auth.vo.AdminLoginVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端认证接口。
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/auth")
public class AdminAuthController {

    private final AdminAuthService adminAuthService;

    /**
     * 管理员账号密码登录。
     *
     * 业务含义：
     * 管理端登录入口，登录成功后返回 ADMIN 体系 token。
     */
    @PostMapping("/login")
    public Result<AdminLoginVO> login(@Valid @RequestBody AdminLoginDTO loginDTO,
                                      HttpServletRequest request) {
        return Result.success(adminAuthService.login(loginDTO, request));
    }
    /**
     * 获取当前管理员信息。
     *
     * 业务含义：
     * 前端刷新页面后，通过该接口恢复登录状态、角色和权限。
     */
    @GetMapping("/me")
    public Result<AdminCurrentUserVO> me() {
        return Result.success(adminAuthService.getCurrentUser());
    }
    /**
     * 管理员退出登录。
     *
     * 业务含义：
     * 退出后当前 token 立即失效。
     */
    @PostMapping("/logout")
    public Result<Boolean> logout() {
        adminAuthService.logout();
        return Result.success(true);
    }
}
