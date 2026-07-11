package com.campus.runner.modules.pricing.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 报价组成明细返回对象。
 *
 * 示例：
 * 基础费 3 元
 * 距离费 2 元
 * 夜间加价 1 元
 */
@Data
public class PriceQuoteComponentVO {

    private Long id;

    /**
     * 组成类型编码。
     */
    private Integer componentType;

    /**
     * 组成类型名称。
     */
    private String componentTypeName;

    private Long ruleId;

    private String ruleCode;

    /**
     * 金额。
     *
     * 优惠可能为负数。
     */
    private BigDecimal amount;

    private String description;

    private Integer sortNo;
}