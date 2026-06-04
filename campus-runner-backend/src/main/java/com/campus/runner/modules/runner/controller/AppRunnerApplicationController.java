package com.campus.runner.modules.runner.controller;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.runner.dto.AppRunnerApplicationSubmitRequest;
import com.campus.runner.modules.runner.service.RunnerApplicationService;
import com.campus.runner.modules.runner.vo.AppRunnerApplicationStatusVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序跑腿员申请接口。
 */
@Validated
@RestController
@RequestMapping("/app-api/v1/runner/applications")
@RequiredArgsConstructor
public class AppRunnerApplicationController {

    private final RunnerApplicationService runnerApplicationService;

    /**
     * 提交跑腿员申请。
     */
    @PostMapping
    public Result<AppRunnerApplicationStatusVO> submitApplication(
            @Valid @RequestBody AppRunnerApplicationSubmitRequest request) {
        StpKit.APP.checkLogin();
        return Result.success(runnerApplicationService.submitApplication(request));
    }

    /**
     * 查询我的跑腿员申请状态。
     */
    @GetMapping("/me")
    public Result<AppRunnerApplicationStatusVO> getMyApplicationStatus() {
        StpKit.APP.checkLogin();
        return Result.success(runnerApplicationService.getMyApplicationStatus());
    }
}