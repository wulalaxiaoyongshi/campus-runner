package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台删除未启用风控规则 DTO。
 */
@Data
public class RiskRuleDeleteDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @Size(max = 500, message = "删除原因长度不能超过500位")
    private String deleteReason;

    @NotNull(message = "version不能为空")
    private Integer version;
}