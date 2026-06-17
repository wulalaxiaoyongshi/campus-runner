package com.campus.runner.modules.dashboard.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.dashboard.service.AdminDashboardService;
import com.campus.runner.modules.dashboard.vo.AdminDashboardOverviewVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端工作台接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/dashboard")
public class AdminDashboardController {

    private final AdminDashboardService
            adminDashboardService;

    /**
     * 查询工作台概览统计。
     *
     * GET /admin-api/v1/dashboard/overview
     */
    @GetMapping("/overview")
    public Result<AdminDashboardOverviewVO>
    getOverview() {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .DASHBOARD_VIEW
        );

        return Result.success(
                adminDashboardService.getOverview()
        );
    }
}