package com.campus.runner.modules.systemconfig.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改系统配置请求体。
 *
 * 对应接口：
 * PUT /admin-api/v1/system-configs/{configKey}
 *
 * 业务规则：
 * 1. 只允许修改 configValue。
 * 2. 必须写入 system_config_history。
 */
@Data
public class SystemConfigUpdateRequest {

    /**
     * 新配置值。
     */
    @NotBlank(message = "配置值不能为空")
    @Size(max = 1000, message = "配置值长度不能超过1000位")
    private String configValue;

    /**
     * 修改原因。
     */
    @Size(max = 255, message = "修改原因长度不能超过255位")
    private String changeReason;
}