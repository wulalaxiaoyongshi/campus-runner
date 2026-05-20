package com.campus.runner.modules.user.controller.app;

import com.campus.runner.common.result.Result;
import com.campus.runner.modules.user.service.AppUserService;
import com.campus.runner.modules.user.vo.AppUserMeVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import com.campus.runner.modules.user.dto.AppUserUpdateDTO;

/**
 * 小程序用户接口。
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/users")
public class AppUserController {

    private final AppUserService appUserService;

    /**
     * 获取当前登录小程序用户。
     *
     * 接口路径：
     * GET /app-api/v1/users/me
     *
     * 是否需要登录：
     * 是。
     */
    @GetMapping("/me")
    public Result<AppUserMeVO> me() {
        return Result.success(appUserService.getCurrentUser());
    }

    /**
     * 修改当前用户信息。
     *
     * 请求方式：
     * PATCH /app-api/v1/users/me
     *
     * 业务含义：
     * 小程序用户修改自己的基础资料。
     *
     * @param updateDTO 修改参数
     * @return 修改后的用户信息
     */
    @PatchMapping("/me")
    public Result<AppUserMeVO> updateCurrentUser(@Valid @RequestBody AppUserUpdateDTO updateDTO) {
        return Result.success(appUserService.updateCurrentUser(updateDTO));
    }
}