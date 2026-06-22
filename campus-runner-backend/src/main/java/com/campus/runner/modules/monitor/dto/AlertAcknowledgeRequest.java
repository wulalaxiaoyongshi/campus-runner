package com.campus.runner.modules.monitor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 确认告警请求。
 *
 * 对应接口：
 * POST /admin-api/v1/monitor/alerts/{alertId}/acknowledge
 */
@Data
public class AlertAcknowledgeRequest {

    /**
     * 幂等请求 ID。
     *
     * 前端每次点击“确认”按钮时生成 UUID。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 确认备注。
     */
    @Size(max = 500, message = "确认备注长度不能超过500位")
    private String remark;
}