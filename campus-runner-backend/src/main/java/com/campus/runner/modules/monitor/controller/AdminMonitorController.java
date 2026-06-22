package com.campus.runner.modules.monitor.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.monitor.dto.AlertAcknowledgeRequest;
import com.campus.runner.modules.monitor.dto.AlertResolveRequest;
import com.campus.runner.modules.monitor.dto.BusinessAlertPageQueryDTO;
import com.campus.runner.modules.monitor.service.AdminMonitorService;
import com.campus.runner.modules.monitor.vo.AdminMonitorOverviewVO;
import com.campus.runner.modules.monitor.vo.BusinessAlertDetailVO;
import com.campus.runner.modules.monitor.vo.BusinessAlertHandleResultVO;
import com.campus.runner.modules.monitor.vo.BusinessAlertPageVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端监控告警控制器。
 *
 * 模块：
 * P01 工程基线、监控与告警。
 *
 * 说明：
 * 1. /actuator/health、/actuator/info、/actuator/prometheus 由 Spring Boot Actuator 自动提供。
 * 2. 本 Controller 只负责业务监控和业务告警。
 * 3. Controller 层只做登录、权限、参数校验和统一返回。
 * 4. 复杂业务逻辑全部放到 AdminMonitorService。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/monitor")
public class AdminMonitorController {

    private final AdminMonitorService adminMonitorService;

    /**
     * 查询监控概览。
     *
     * GET /admin-api/v1/monitor/overview
     *
     * 权限：
     * monitor:overview:query
     */
    @GetMapping("/overview")
    public Result<AdminMonitorOverviewVO> getOverview() {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .MONITOR_OVERVIEW_QUERY
        );

        return Result.success(
                adminMonitorService.getOverview()
        );
    }

    /**
     * 分页查询业务告警。
     *
     * GET /admin-api/v1/monitor/alerts
     *
     * 权限：
     * monitor:alert:query
     */
    @GetMapping("/alerts")
    public Result<PageResult<BusinessAlertPageVO>> pageAlerts(
            @Valid BusinessAlertPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .MONITOR_ALERT_QUERY
        );

        return Result.success(
                adminMonitorService.pageAlerts(queryDTO)
        );
    }

    /**
     * 查询业务告警详情。
     *
     * GET /admin-api/v1/monitor/alerts/{alertId}
     *
     * 权限：
     * monitor:alert:query
     */
    @GetMapping("/alerts/{alertId}")
    public Result<BusinessAlertDetailVO> getAlertDetail(
            @PathVariable
            @Positive(message = "告警ID必须大于0")
            Long alertId) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .MONITOR_ALERT_QUERY
        );

        return Result.success(
                adminMonitorService.getAlertDetail(alertId)
        );
    }

    /**
     * 确认业务告警。
     *
     * POST /admin-api/v1/monitor/alerts/{alertId}/acknowledge
     *
     * 权限：
     * monitor:alert:acknowledge
     */
    @PostMapping("/alerts/{alertId}/acknowledge")
    public Result<BusinessAlertHandleResultVO> acknowledgeAlert(
            @PathVariable
            @Positive(message = "告警ID必须大于0")
            Long alertId,
            @Valid @RequestBody
            AlertAcknowledgeRequest request) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .MONITOR_ALERT_ACKNOWLEDGE
        );

        return Result.success(
                adminMonitorService.acknowledgeAlert(
                        alertId,
                        request
                )
        );
    }

    /**
     * 解决业务告警。
     *
     * POST /admin-api/v1/monitor/alerts/{alertId}/resolve
     *
     * 权限：
     * monitor:alert:resolve
     */
    @PostMapping("/alerts/{alertId}/resolve")
    public Result<BusinessAlertHandleResultVO> resolveAlert(
            @PathVariable
            @Positive(message = "告警ID必须大于0")
            Long alertId,
            @Valid @RequestBody
            AlertResolveRequest request) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .MONITOR_ALERT_RESOLVE
        );

        return Result.success(
                adminMonitorService.resolveAlert(
                        alertId,
                        request
                )
        );
    }
}