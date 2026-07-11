package com.campus.runner.modules.pricing.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.pricing.dto.PriceSimulationDTO;
import com.campus.runner.modules.pricing.dto.PricingRulePageQueryDTO;
import com.campus.runner.modules.pricing.dto.PricingRuleSaveDTO;
import com.campus.runner.modules.pricing.dto.PricingRuleStatusDTO;
import com.campus.runner.modules.pricing.vo.PriceSimulationVO;
import com.campus.runner.modules.pricing.vo.PricingRuleVO;

/**
 * 后台智能定价服务。
 *
 * 对应 AdminPricing 7 个接口。
 */
public interface AdminPricingService {

    /**
     * 分页查询定价规则。
     */
    PageResult<PricingRuleVO> pagePricingRules(
            PricingRulePageQueryDTO queryDTO
    );

    /**
     * 新增定价规则。
     */
    PricingRuleVO createPricingRule(
            PricingRuleSaveDTO saveDTO
    );

    /**
     * 查询定价规则详情。
     */
    PricingRuleVO getPricingRule(
            Long ruleId
    );

    /**
     * 修改定价规则。
     */
    PricingRuleVO updatePricingRule(
            Long ruleId,
            PricingRuleSaveDTO saveDTO
    );

    /**
     * 删除未生效或禁用的定价规则。
     */
    Boolean deletePricingRule(
            Long ruleId
    );

    /**
     * 启用或禁用定价规则。
     */
    PricingRuleVO updatePricingRuleStatus(
            Long ruleId,
            PricingRuleStatusDTO statusDTO
    );

    /**
     * 模拟计算订单价格。
     */
    PriceSimulationVO simulateOrderPricing(
            PriceSimulationDTO simulationDTO
    );
}