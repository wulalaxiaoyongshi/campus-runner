package com.campus.runner.modules.runner.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.runner.dto.AdminRunnerPageQueryDTO;
import com.campus.runner.modules.runner.dto.AdminRunnerStatusUpdateRequest;
import com.campus.runner.modules.runner.service.RunnerService;
import com.campus.runner.modules.runner.vo.AdminRunnerPageVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 后台跑腿员管理接口。
 */
@Validated
@RestController
@RequestMapping("/admin-api/v1/runners")
@RequiredArgsConstructor
public class AdminRunnerController {

    private final RunnerService runnerService;

    /**
     * 查询跑腿员列表。
     */
    @GetMapping
    public Result<PageResult<AdminRunnerPageVO>> pageRunners(
            @Valid AdminRunnerPageQueryDTO queryDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.RUNNER_LIST);

        return Result.success(runnerService.pageAdminRunners(queryDTO));
    }

    /**
     * 冻结或解冻跑腿员。
     */
    @PatchMapping("/{runnerId}/status")
    public Result<Boolean> updateRunnerStatus(
            @PathVariable @Positive(message = "跑腿员ID必须大于0") Long runnerId,
            @Valid @RequestBody AdminRunnerStatusUpdateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.RUNNER_STATUS);

        return Result.success(runnerService.updateRunnerStatus(runnerId, request));
    }
}