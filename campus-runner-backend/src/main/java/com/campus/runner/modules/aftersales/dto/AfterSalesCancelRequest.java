package com.campus.runner.modules.aftersales.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * App 端撤回/取消售后案件请求。
 *
 * 主要用于：
 * 1. 用户撤回投诉；
 * 2. 后续如果开放其他售后类型撤回，也可复用。
 */
@Data
public class AfterSalesCancelRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @Size(max = 500, message = "撤回原因长度不能超过500位")
    private String cancelReason;
}