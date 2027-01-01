package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Map;

/**
 * 确认智能下单草稿并创建正式订单。
 */
@Data
public class AiOrderConfirmRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(min = 8, max = 64, message = "requestId长度必须在8到64位之间")
    private String requestId;

    @NotNull(message = "draftVersion不能为空")
    @PositiveOrZero(message = "draftVersion不能小于0")
    private Long draftVersion;

    @NotNull(message = "quoteId不能为空")
    @Positive(message = "quoteId必须大于0")
    private Long quoteId;

    /**
     * 必须显式为 true，避免前端误传 false 时仍创建订单。
     */
    @NotNull(message = "confirm不能为空")
    @AssertTrue(message = "confirm必须为true")
    private Boolean confirm;

    /**
     * 报价后仅允许修改不影响价格和 ETA 的字段。
     * Service 仍会执行白名单校验，不能只依赖前端。
     */
    private Map<String, Object> finalOverrides;
}
