package com.campus.runner.modules.pricing.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 后台模拟计价返回对象。
 *
 * 注意：
 * 模拟计价不保存 price_quote 表，
 * 所以这里没有 quoteId、quoteNo、expiresAt。
 */
@Data
public class PriceSimulationVO {

    private Long categoryId;

    private Long pickupLocationId;

    private Long deliveryLocationId;

    private Integer distanceMeters;

    private BigDecimal weightKg;

    private BigDecimal baseAmount;

    private BigDecimal totalAmount;

    private String currency;

    /**
     * 本次模拟使用的规则版本。
     */
    private String ruleVersion;

    /**
     * 价格组成明细。
     */
    private List<PriceQuoteComponentVO> components;
}