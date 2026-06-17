package com.campus.runner.modules.log.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.log.dto.AdminLoginLogPageQueryDTO;
import com.campus.runner.modules.log.service.AdminLoginLogService;
import com.campus.runner.modules.log.vo.AdminLoginLogPageVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端登录日志接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/login-logs")
public class AdminLoginLogController {

    private final AdminLoginLogService
            adminLoginLogService;

    /**
     * 分页查询登录日志。
     *
     * GET /admin-api/v1/login-logs
     */
    @GetMapping
    public Result<PageResult<AdminLoginLogPageVO>>
    pageLoginLogs(
            @Valid AdminLoginLogPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .LOGIN_LOG_LIST
        );

        return Result.success(
                adminLoginLogService.pageLoginLogs(
                        queryDTO
                )
        );
    }
}