package com.campus.runner.modules.realtime.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 在线状态更新请求。
 */
@Data
public class PresenceUpdateRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * ONLINE / AWAY / BUSY / OFFLINE
     */
    @NotBlank(message = "presenceStatus不能为空")
    @Size(max = 32, message = "presenceStatus长度不能超过32位")
    private String presenceStatus;

    @Size(max = 128, message = "deviceId长度不能超过128位")
    private String deviceId;

    @Size(max = 64, message = "clientType长度不能超过64位")
    private String clientType;
}