package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台分派风控案件 DTO。
 */
@Data
public class RiskCaseAssignDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @NotNull(message = "分派管理员ID不能为空")
    private Long assignedAdminId;

    @Size(max = 500, message = "分派原因长度不能超过500位")
    private String assignReason;

    /**
     * 乐观锁版本号。
     */
    @NotNull(message = "version不能为空")
    private Integer version;
}