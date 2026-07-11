package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台移除风险名单 DTO。
 */
@Data
public class RiskBlacklistRemoveDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @NotBlank(message = "移除原因不能为空")
    @Size(max = 500, message = "移除原因长度不能超过500位")
    private String removeReason;

    /**
     * 乐观锁版本号。
     */
    @NotNull(message = "version不能为空")
    private Integer version;
}