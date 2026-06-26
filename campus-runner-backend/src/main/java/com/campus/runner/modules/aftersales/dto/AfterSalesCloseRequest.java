package com.campus.runner.modules.aftersales.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台关闭售后案件请求。
 *
 * POST /admin-api/v1/after-sales-cases/{caseId}/close
 */
@Data
public class AfterSalesCloseRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 关闭后的状态：
     * 4已解决，5已关闭，6已驳回。
     */
    @NotNull(message = "关闭状态不能为空")
    private Integer closeStatus;

    @NotBlank(message = "关闭原因不能为空")
    @Size(max = 500, message = "关闭原因长度不能超过500位")
    private String closeReason;

    /**
     * 是否生成用户可见时间线。
     */
    private Boolean visibleToUser = true;
}