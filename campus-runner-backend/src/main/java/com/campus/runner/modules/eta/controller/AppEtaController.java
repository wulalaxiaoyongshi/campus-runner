package com.campus.runner.modules.eta.controller;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.eta.dto.EtaEstimateDTO;
import com.campus.runner.modules.eta.dto.EtaHistoryQueryDTO;
import com.campus.runner.modules.eta.service.AppEtaService;
import com.campus.runner.modules.eta.vo.EtaEstimateVO;
import com.campus.runner.modules.eta.vo.EtaHistoryListVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序端 ETA Controller。
 *
 * 对应 P07 小程序端 3 个接口：
 * 1. 下单前估算 ETA。
 * 2. 查询订单最新 ETA。
 * 3. 查询订单 ETA 历史。
 *
 * 企业级重点：
 * 1. App 接口只校验登录。
 * 2. 订单归属、防越权校验放在 AppEtaServiceImpl。
 * 3. 下单前估算使用 requestId + idempotent_record 做幂等。
 * 4. 最新 ETA 使用 Redis 缓存。
 */
@Tag(name = "AppEta", description = "小程序 ETA 配送时间预测")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1")
public class AppEtaController {

    private final AppEtaService appEtaService;

    /**
     * 下单前估算配送 ETA。
     *
     * 接口：
     * POST /app-api/v1/eta/estimate
     *
     * 业务场景：
     * 用户在创建订单页面选择分类、取件点、送达点、重量后，
     * 点击“预计送达时间”，后端返回预计耗时和预计送达时间。
     */
    @Operation(summary = "下单前估算配送 ETA")
    @PostMapping("/eta/estimate")
    public Result<EtaEstimateVO> estimateBeforeOrder(
            @Valid @RequestBody EtaEstimateDTO estimateDTO) {

        StpKit.APP.checkLogin();

        EtaEstimateVO vo = appEtaService.estimateBeforeOrder(estimateDTO);

        return Result.success(vo);
    }

    /**
     * 查询订单最新 ETA。
     *
     * 接口：
     * GET /app-api/v1/orders/{orderId}/eta
     *
     * 业务场景：
     * 用户或跑腿员进入订单详情页时，
     * 查询当前订单预计还有多久送达。
     */
    @Operation(summary = "查询订单最新 ETA")
    @GetMapping("/orders/{orderId}/eta")
    public Result<EtaEstimateVO> getOrderLatestEta(
            @PathVariable Long orderId) {

        StpKit.APP.checkLogin();

        EtaEstimateVO vo =
                appEtaService.getOrderLatestEta(orderId);

        return Result.success(vo);
    }

    /**
     * 查询订单 ETA 历史。
     *
     * 接口：
     * GET /app-api/v1/orders/{orderId}/eta-history
     *
     * 业务场景：
     * 展示 ETA 从订单创建、接单、取件、位置变化后的预测变化。
     */
    @Operation(summary = "查询订单 ETA 历史")
    @GetMapping("/orders/{orderId}/eta-history")
    public Result<EtaHistoryListVO> getOrderEtaHistory(
            @PathVariable Long orderId,
            @Valid @ModelAttribute EtaHistoryQueryDTO queryDTO) {

        StpKit.APP.checkLogin();

        EtaHistoryListVO vo =
                appEtaService.getOrderEtaHistory(
                        orderId,
                        queryDTO
                );

        return Result.success(vo);
    }
}