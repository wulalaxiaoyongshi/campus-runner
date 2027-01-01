package com.campus.runner.modules.pricing.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 价格报价返回对象。
 */
@Data
public class PriceQuoteVO {

    private Long id;

    /** P15/OpenAPI-compatible alias of {@link #id}. */
    private Long quoteId;

    private String quoteNo;

    private Long userId;

    private Long categoryId;

    private Long pickupLocationId;

    private Long deliveryLocationId;

    /**
     * 距离，单位米。
     */
    private Integer distanceMeters;

    /**
     * 重量，单位 kg。
     */
    private BigDecimal weightKg;

    /**
     * 基础金额。
     */
    private BigDecimal baseAmount;

    /** Total before discount components are applied. */
    private BigDecimal originalAmount;

    /** Absolute value of all discount components. */
    private BigDecimal discountAmount;

    /**
     * 最终金额。
     */
    private BigDecimal totalAmount;

    /** P15 display alias; the payable amount is always the server quote total. */
    private BigDecimal payableAmount;

    /**
     * 币种。
     */
    private String currency;

    /**
     * 报价状态：
     * 1有效，2已过期，3已使用，4已取消。
     */
    private Integer status;

    private String statusName;

    /**
     * 定价规则版本快照。
     */
    private String ruleVersion;

    /** P15/OpenAPI-compatible alias of {@link #ruleVersion}. */
    private String pricingVersion;

    /**
     * 过期时间。
     */
    private LocalDateTime expiresAt;

    /**
     * 是否已过期。
     */
    private Boolean expired;

    /**
     * 使用该报价创建的订单 ID。
     */
    private Long usedOrderId;

    /**
     * 报价组成明细。
     */
    private List<PriceQuoteComponentVO> components;

    private LocalDateTime createTime;

    /** P15/OpenAPI-compatible alias of {@link #createTime}. */
    private LocalDateTime generatedAt;
}
