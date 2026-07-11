package com.campus.runner.modules.eta.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.eta.dto.EtaBacktestStartDTO;
import com.campus.runner.modules.eta.dto.EtaConfigUpdateDTO;
import com.campus.runner.modules.eta.dto.EtaModelMetricQueryDTO;
import com.campus.runner.modules.eta.service.AdminEtaService;
import com.campus.runner.modules.eta.vo.EtaBacktestJobVO;
import com.campus.runner.modules.eta.vo.EtaConfigVO;
import com.campus.runner.modules.eta.vo.EtaModelMetricListVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台 ETA 管理 Controller。
 *
 * 对应 P07 后台 4 个接口：
 * 1. 启动 ETA 回测任务。
 * 2. 查询 ETA 配置。
 * 3. 修改 ETA 配置。
 * 4. 查询 ETA 模型指标。
 *
 * 企业级重点：
 * 1. Controller 只负责 HTTP 入参、登录、权限、统一返回。
 * 2. 业务逻辑全部放到 AdminEtaServiceImpl。
 * 3. 启动回测接口不直接执行回测，只创建任务并写 outbox_event。
 * 4. 真正 MQ 投递由通用 Outbox 扫描器处理。
 */
@Tag(name = "AdminEta", description = "后台 ETA 配送时间预测管理")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/eta")
public class AdminEtaController {

    private final AdminEtaService adminEtaService;

    /**
     * 启动 ETA 回测任务。
     *
     * 接口：
     * POST /admin-api/v1/eta/backtests
     *
     * 权限：
     * eta:model:backtest
     *
     * 返回：
     * 202 Accepted
     *
     * 为什么返回 202：
     * 回测是异步任务，接口只表示任务已接收，不表示已经执行完成。
     */
    @Operation(summary = "启动 ETA 回测任务")
    @PostMapping("/backtests")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Result<EtaBacktestJobVO> startBacktest(
            @Valid @RequestBody EtaBacktestStartDTO startDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.ETA_MODEL_BACKTEST
        );

        EtaBacktestJobVO vo =
                adminEtaService.startBacktest(startDTO);

        return Result.success(vo);
    }

    /**
     * 查询 ETA 配置。
     *
     * 接口：
     * GET /admin-api/v1/eta/config
     *
     * 权限：
     * eta:config:query
     */
    @Operation(summary = "查询 ETA 配置")
    @GetMapping("/config")
    public Result<EtaConfigVO> getConfig() {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.ETA_CONFIG_QUERY
        );

        EtaConfigVO vo =
                adminEtaService.getConfig();

        return Result.success(vo);
    }

    /**
     * 修改 ETA 配置。
     *
     * 接口：
     * PUT /admin-api/v1/eta/config
     *
     * 权限：
     * eta:config:update
     *
     * 注意：
     * 前端必须传 version。
     * 后端 Service 会使用 version 做乐观锁更新。
     */
    @Operation(summary = "修改 ETA 配置")
    @PutMapping("/config")
    public Result<EtaConfigVO> updateConfig(
            @Valid @RequestBody EtaConfigUpdateDTO updateDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.ETA_CONFIG_UPDATE
        );

        EtaConfigVO vo =
                adminEtaService.updateConfig(updateDTO);

        return Result.success(vo);
    }

    /**
     * 查询 ETA 模型指标。
     *
     * 接口：
     * GET /admin-api/v1/eta/model-metrics
     *
     * 权限：
     * eta:model:query
     */
    @Operation(summary = "查询 ETA 模型指标")
    @GetMapping("/model-metrics")
    public Result<EtaModelMetricListVO> getModelMetrics(
            @Valid @ModelAttribute EtaModelMetricQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.ETA_MODEL_QUERY
        );

        EtaModelMetricListVO vo =
                adminEtaService.getModelMetrics(queryDTO);

        return Result.success(vo);
    }
}