package com.campus.runner.modules.pricing.engine;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 一次完整计价结果。
 *
 * Admin 模拟计价和 App 创建报价都会返回这个对象。
 */
@Data
@Builder
public class PricingCalculateResult {

    /**
     * 基础金额。
     *
     * 一般来自基础价规则。
     */
    private BigDecimal baseAmount;

    /**
     * 最终金额。
     */
    private BigDecimal totalAmount;

    /**
     * 币种。
     */
    private String currency;

    /**
     * 本次计价使用的规则版本。
     */
    private String ruleVersion;

    /**
     * 距离，单位米。
     */
    private Integer distanceMeters;

    /**
     * 重量，单位 kg。
     */
    private BigDecimal weightKg;

    /**
     * 价格组成明细。
     */
    private List<PricingComponentResult> components;
}