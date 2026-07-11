package com.campus.runner.modules.pricing.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 启用或禁用定价规则请求。
 *
 * PATCH /admin-api/v1/pricing/rules/{ruleId}/status
 */
@Data
public class PricingRuleStatusDTO {

    /**
     * 幂等请求 ID。
     */
    @Size(max = 64, message = "requestId 长度不能超过 64")
    private String requestId;

    /**
     * 是否启用：
     * 0禁用，1启用。
     */
    @NotNull(message = "启用状态不能为空")
    private Integer enabled;

    /**
     * 当前版本号。
     *
     * 用于乐观锁，防止两个管理员同时改状态。
     */
    @NotNull(message = "版本号不能为空")
    private Integer version;
}