package com.campus.runner.modules.pricing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 刷新价格报价请求。
 *
 * POST /app-api/v1/pricing/quotes/{quoteId}/refresh
 *
 * 业务含义：
 * 原报价快过期或已经过期时，根据原始报价入参重新计算一份新报价。
 */
@Data
public class PriceQuoteRefreshDTO {

    /**
     * 客户端幂等请求 ID。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过 64")
    private String requestId;
}