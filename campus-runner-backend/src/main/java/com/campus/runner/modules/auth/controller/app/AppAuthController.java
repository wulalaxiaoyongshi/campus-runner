package com.campus.runner.modules.auth.controller.app;

import com.campus.runner.common.result.Result;
import com.campus.runner.modules.auth.dto.WxLoginDTO;
import com.campus.runner.modules.auth.service.AppAuthService;
import com.campus.runner.modules.auth.vo.AppLoginVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序端认证接口。
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/auth")
public class AppAuthController {

    private final AppAuthService appAuthService;

    /**
     * 微信小程序登录。
     *
     * 接口路径：
     * POST /app-api/v1/auth/wx-login
     *
     * 是否需要登录：
     * 否。
     */
    @PostMapping("/wx-login")
    public Result<AppLoginVO> wxLogin(@Valid @RequestBody WxLoginDTO loginDTO,
                                      HttpServletRequest request) {
        return Result.success(appAuthService.wxLogin(loginDTO, request));
    }

    /**
     * 小程序退出登录。
     *
     * 接口路径：
     * POST /app-api/v1/auth/logout
     *
     * 是否需要登录：
     * 是。
     */
    @PostMapping("/logout")
    public Result<Boolean> logout() {
        appAuthService.logout();
        return Result.success(true);
    }
}