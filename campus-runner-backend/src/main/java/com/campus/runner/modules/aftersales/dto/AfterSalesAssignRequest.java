package com.campus.runner.modules.aftersales.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台分派售后案件请求。
 *
 * POST /admin-api/v1/after-sales-cases/{caseId}/assign
 */
@Data
public class AfterSalesAssignRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @NotNull(message = "处理管理员ID不能为空")
    private Long assigneeAdminId;

    @Size(max = 500, message = "分派备注长度不能超过500位")
    private String remark;
}