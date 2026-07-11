package com.campus.runner.modules.realtime.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * WebSocket 一次性凭证签发请求。
 */
@Data
public class WebSocketTicketRequest {

    /**
     * 幂等请求 ID。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 客户端类型：
     * WECHAT_MINI_PROGRAM / ADMIN_WEB
     */
    @NotBlank(message = "clientType不能为空")
    @Size(max = 64, message = "clientType长度不能超过64位")
    private String clientType;

    /**
     * 设备 ID。
     */
    @Size(max = 128, message = "deviceId长度不能超过128位")
    private String deviceId;
}