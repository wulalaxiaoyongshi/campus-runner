package com.campus.runner.modules.pricing.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 后台分页查询定价规则请求参数。
 *
 * GET /admin-api/v1/pricing/rules
 */
@Data
public class PricingRulePageQueryDTO {

    /**
     * 当前页码。
     */
    @Min(value = 1, message = "pageNo 必须大于等于 1")
    private Long pageNo = 1L;

    /**
     * 每页数量。
     */
    @Min(value = 1, message = "pageSize 必须大于等于 1")
    @Max(value = 100, message = "pageSize 不能超过 100")
    private Long pageSize = 10L;

    /**
     * 规则编码，支持模糊查询。
     */
    private String ruleCode;

    /**
     * 规则名称，支持模糊查询。
     */
    private String ruleName;

    /**
     * 规则类型：
     * 1基础价，2距离加价，3时间加价，4重量加价，5分类加价，6优惠。
     */
    private Integer ruleType;

    /**
     * 是否启用：0禁用，1启用。
     */
    private Integer enabled;
}