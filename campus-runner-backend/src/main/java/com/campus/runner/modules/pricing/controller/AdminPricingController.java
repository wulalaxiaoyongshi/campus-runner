package com.campus.runner.modules.pricing.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.pricing.dto.PriceSimulationDTO;
import com.campus.runner.modules.pricing.dto.PricingRulePageQueryDTO;
import com.campus.runner.modules.pricing.dto.PricingRuleSaveDTO;
import com.campus.runner.modules.pricing.dto.PricingRuleStatusDTO;
import com.campus.runner.modules.pricing.service.AdminPricingService;
import com.campus.runner.modules.pricing.vo.PriceSimulationVO;
import com.campus.runner.modules.pricing.vo.PricingRuleVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 后台智能定价管理接口。
 *
 * 对应 P06 智能定价规则版后台 7 个接口：
 * 1. 分页查询定价规则
 * 2. 新增定价规则
 * 3. 查询定价规则详情
 * 4. 修改定价规则
 * 5. 删除定价规则
 * 6. 启用或禁用定价规则
 * 7. 模拟计算订单价格
 *
 * 技术点：
 * 1. Controller 只做登录校验、权限校验、参数接收、Result 包装。
 * 2. 真正业务逻辑放在 AdminPricingServiceImpl。
 * 3. 后台接口统一使用 StpKit.ADMIN。
 * 4. 权限码来自 PermissionCodeConstant.Admin，必须和 admin_permission 表一致。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/pricing")
public class AdminPricingController {

    private final AdminPricingService adminPricingService;

    /**
     * P06-01 分页查询定价规则。
     *
     * GET /admin-api/v1/pricing/rules
     */
    @GetMapping("/rules")
    public Result<PageResult<PricingRuleVO>> pagePricingRules(
            @Valid PricingRulePageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.PRICING_RULE_QUERY
        );

        return Result.success(
                adminPricingService.pagePricingRules(queryDTO)
        );
    }

    /**
     * P06-02 新增定价规则。
     *
     * POST /admin-api/v1/pricing/rules
     *
     * 企业级重点：
     * 1. requestId 必填。
     * 2. Service 层会用 idempotent_record 做幂等。
     */
    @PostMapping("/rules")
    public Result<PricingRuleVO> createPricingRule(
            @Valid @RequestBody PricingRuleSaveDTO saveDTO) {

        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.PRICING_RULE_CREATE
        );

        return Result.success(
                adminPricingService.createPricingRule(saveDTO)
        );
    }

    /**
     * P06-03 查询定价规则详情。
     *
     * GET /admin-api/v1/pricing/rules/{ruleId}
     */
    @GetMapping("/rules/{ruleId}")
    public Result<PricingRuleVO> getPricingRule(
            @PathVariable
            @Positive(message = "规则ID必须大于0")
            Long ruleId) {

        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.PRICING_RULE_QUERY
        );

        return Result.success(
                adminPricingService.getPricingRule(ruleId)
        );
    }

    /**
     * P06-04 修改定价规则。
     *
     * PUT /admin-api/v1/pricing/rules/{ruleId}
     *
     * 企业级重点：
     * 1. version 必填。
     * 2. Service 层使用 WHERE id=? AND version=? 做乐观锁。
     * 3. 修改成功后 version = version + 1。
     */
    @PutMapping("/rules/{ruleId}")
    public Result<PricingRuleVO> updatePricingRule(
            @PathVariable
            @Positive(message = "规则ID必须大于0")
            Long ruleId,
            @Valid @RequestBody PricingRuleSaveDTO saveDTO) {

        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.PRICING_RULE_UPDATE
        );

        return Result.success(
                adminPricingService.updatePricingRule(
                        ruleId,
                        saveDTO
                )
        );
    }

    /**
     * P06-06 删除未生效或禁用的定价规则。
     *
     * DELETE /admin-api/v1/pricing/rules/{ruleId}
     *
     * 注意：
     * 只有未生效或已禁用的规则允许删除。
     * 已经生效过的规则不建议删除，否则历史报价不好追溯。
     */
    @DeleteMapping("/rules/{ruleId}")
    public Result<Boolean> deletePricingRule(
            @PathVariable
            @Positive(message = "规则ID必须大于0")
            Long ruleId) {

        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.PRICING_RULE_DELETE
        );

        return Result.success(
                adminPricingService.deletePricingRule(ruleId)
        );
    }

    /**
     * P06-05 启用或禁用定价规则。
     *
     * PATCH /admin-api/v1/pricing/rules/{ruleId}/status
     *
     * 企业级重点：
     * 1. version 必填。
     * 2. 防止两个管理员同时修改规则状态。
     */
    @PatchMapping("/rules/{ruleId}/status")
    public Result<PricingRuleVO> updatePricingRuleStatus(
            @PathVariable
            @Positive(message = "规则ID必须大于0")
            Long ruleId,
            @Valid @RequestBody PricingRuleStatusDTO statusDTO) {

        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.PRICING_RULE_STATUS
        );

        return Result.success(
                adminPricingService.updatePricingRuleStatus(
                        ruleId,
                        statusDTO
                )
        );
    }

    /**
     * P06-07 模拟计算订单价格。
     *
     * POST /admin-api/v1/pricing/simulations
     *
     * 业务含义：
     * 管理员配置规则后，可以输入一个订单场景，
     * 看看系统会算出多少钱。
     *
     * 注意：
     * 这个接口只计算，不写 price_quote 表。
     */
    @PostMapping("/simulations")
    public Result<PriceSimulationVO> simulateOrderPricing(
            @Valid @RequestBody PriceSimulationDTO simulationDTO) {

        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.PRICING_SIMULATION
        );

        return Result.success(
                adminPricingService.simulateOrderPricing(
                        simulationDTO
                )
        );
    }
}