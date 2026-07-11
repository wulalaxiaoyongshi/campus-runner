package com.campus.runner.modules.risk.controller;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.risk.dto.RiskAppealCreateDTO;
import com.campus.runner.modules.risk.dto.RiskAppealPageQueryDTO;
import com.campus.runner.modules.risk.dto.RiskDeviceContextReportDTO;
import com.campus.runner.modules.risk.service.AppRiskService;
import com.campus.runner.modules.risk.vo.RiskAppealVO;
import com.campus.runner.modules.risk.vo.RiskDeviceContextVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * P09 小程序端异常交易与风控 Controller。
 *
 * 小程序端共 3 个接口：
 * 1. 提交风控申诉；
 * 2. 分页查询我的风控申诉；
 * 3. 上报设备上下文。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/risk")
public class AppRiskController {

    private final AppRiskService appRiskService;

    /**
     * 提交风控申诉。
     *
     * POST /app-api/v1/risk/appeals
     */
    @PostMapping("/appeals")
    public Result<RiskAppealVO> submitAppeal(
            @Valid @RequestBody RiskAppealCreateDTO createDTO) {

        StpKit.APP.checkLogin();

        return Result.success(
                appRiskService.submitAppeal(createDTO)
        );
    }

    /**
     * 分页查询我的风控申诉。
     *
     * GET /app-api/v1/risk/appeals
     */
    @GetMapping("/appeals")
    public Result<PageResult<RiskAppealVO>> pageMyAppeals(
            @Valid @ModelAttribute RiskAppealPageQueryDTO queryDTO) {

        StpKit.APP.checkLogin();

        return Result.success(
                appRiskService.pageMyAppeals(queryDTO)
        );
    }

    /**
     * 上报设备上下文。
     *
     * POST /app-api/v1/risk/device-context
     *
     * 建议小程序在这些时机调用：
     * 1. 登录成功后；
     * 2. 进入首页后；
     * 3. 下单前；
     * 4. 接单前；
     * 5. 支付前。
     */
    @PostMapping("/device-context")
    public Result<RiskDeviceContextVO> reportDeviceContext(
            @Valid @RequestBody RiskDeviceContextReportDTO reportDTO) {

        StpKit.APP.checkLogin();

        return Result.success(
                appRiskService.reportDeviceContext(reportDTO)
        );
    }
}