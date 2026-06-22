package com.campus.runner.modules.monitor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 解决告警请求。
 *
 * 对应接口：
 * POST /admin-api/v1/monitor/alerts/{alertId}/resolve
 */
@Data
public class AlertResolveRequest {

    /**
     * 幂等请求 ID。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 解决说明。
     */
    @NotBlank(message = "解决说明不能为空")
    @Size(max = 500, message = "解决说明长度不能超过500位")
    private String resolveRemark;
}