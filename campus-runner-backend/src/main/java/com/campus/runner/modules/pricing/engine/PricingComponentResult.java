package com.campus.runner.modules.pricing.engine;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 单条价格组成计算结果。
 *
 * 业务含义：
 * 一个订单价格不是凭空出现的，而是由多条规则叠加出来的。
 *
 * 示例：
 * 1. 基础费：3 元
 * 2. 距离费：2 元
 * 3. 夜间加价：2 元
 * 4. 优惠：-1 元
 *
 * 最终价格 = 3 + 2 + 2 - 1 = 6 元。
 */
@Data
@Builder
public class PricingComponentResult {

    /**
     * 命中的规则 ID。
     */
    private Long ruleId;

    /**
     * 命中的规则编码。
     */
    private String ruleCode;

    /**
     * 价格组成类型。
     *
     * 见 PriceComponentTypeEnum。
     */
    private Integer componentType;

    /**
     * 金额。
     *
     * 注意：
     * 优惠可以是负数。
     */
    private BigDecimal amount;

    /**
     * 展示说明。
     */
    private String description;

    /**
     * 排序号。
     */
    private Integer sortNo;
}