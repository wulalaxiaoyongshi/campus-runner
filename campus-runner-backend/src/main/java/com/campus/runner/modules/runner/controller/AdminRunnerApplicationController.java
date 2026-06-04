package com.campus.runner.modules.runner.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.runner.dto.*;
import com.campus.runner.modules.runner.service.RunnerApplicationService;
import com.campus.runner.modules.runner.vo.AdminRunnerApplicationDetailVO;
import com.campus.runner.modules.runner.vo.AdminRunnerApplicationPageVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 后台跑腿员申请管理接口。
 */
@Validated
@RestController
@RequestMapping("/admin-api/v1/runner/applications")
@RequiredArgsConstructor
public class AdminRunnerApplicationController {

    private final RunnerApplicationService runnerApplicationService;

    /**
     * 查询跑腿员申请列表。
     */
    @GetMapping
    public Result<PageResult<AdminRunnerApplicationPageVO>> pageApplications(
            @Valid AdminRunnerApplicationPageQueryDTO queryDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.RUNNER_APPLICATION_LIST);

        return Result.success(runnerApplicationService.pageAdminApplications(queryDTO));
    }

    /**
     * 查询跑腿员申请详情。
     */
    @GetMapping("/{applicationId}")
    public Result<AdminRunnerApplicationDetailVO> getApplicationDetail(
            @PathVariable @Positive(message = "申请ID必须大于0") Long applicationId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.RUNNER_APPLICATION_DETAIL);

        return Result.success(runnerApplicationService.getAdminApplicationDetail(applicationId));
    }

    /**
     * 审核通过跑腿员申请。
     */
    @PostMapping("/{applicationId}/approve")
    public Result<Boolean> approveApplication(
            @PathVariable @Positive(message = "申请ID必须大于0") Long applicationId,
            @Valid @RequestBody(required = false) AdminRunnerApplicationApproveRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.RUNNER_APPLICATION_APPROVE);

        return Result.success(runnerApplicationService.approveApplication(applicationId, request));
    }

    /**
     * 审核拒绝跑腿员申请。
     */
    @PostMapping("/{applicationId}/reject")
    public Result<Boolean> rejectApplication(
            @PathVariable @Positive(message = "申请ID必须大于0") Long applicationId,
            @Valid @RequestBody AdminRunnerApplicationRejectRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.RUNNER_APPLICATION_REJECT);

        return Result.success(runnerApplicationService.rejectApplication(applicationId, request));
    }
}