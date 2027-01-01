package com.campus.runner.modules.pricing.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * App 创建订单价格报价请求。
 *
 * POST /app-api/v1/pricing/quotes
 *
 * 业务含义：
 * 用户正式创建订单前，先根据分类、取件点、送达点、重量、时间生成报价。
 *
 * 注意：
 * 1. 前端不能自己决定订单金额。
 * 2. 后端生成报价后，创建订单时必须带 priceQuoteId。
 */
@Data
public class PriceQuoteCreateDTO {

    /** Internal P15 association; ordinary P06 clients leave it null. */
    private Long orderDraftId;

    /**
     * 客户端幂等请求 ID。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过 64")
    private String requestId;

    /**
     * 分类 ID。
     */
    @NotNull(message = "分类ID不能为空")
    private Long categoryId;

    /**
     * 取件地点 ID。
     */
    private Long pickupLocationId;

    /**
     * 送达地点 ID。
     */
    @NotNull(message = "送达地点ID不能为空")
    private Long deliveryLocationId;

    /**
     * 重量，单位 kg。
     */
    @DecimalMin(value = "0.00", message = "重量不能小于 0")
    @Digits(integer = 8, fraction = 2, message = "重量格式不合法")
    private BigDecimal weightKg;

    /**
     * 期望送达时间。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expectDeliveryTime;
}
