package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * P11 后台修改 AI 工具启用配置 DTO。
 *
 * 对应接口：
 * PUT /admin-api/v1/ai/tools/{toolName}
 */
@Data
public class AiToolUpdateDTO {

    /**
     * 前端幂等请求 ID。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 工具描述。
     */
    @NotBlank(message = "工具描述不能为空")
    @Size(max = 512, message = "工具描述长度不能超过512位")
    private String toolDesc;

    /**
     * 工具入参 JSON Schema。
     */
    @NotBlank(message = "工具入参Schema不能为空")
    private String inputSchemaJson;

    /**
     * 工具风险等级：1低，2中，3高，4严重。
     */
    @NotNull(message = "riskLevel不能为空")
    private Integer riskLevel;

    /**
     * 是否启用：0否，1是。
     */
    @NotNull(message = "enabled不能为空")
    private Integer enabled;

    /**
     * 工具超时时间，单位秒。
     */
    @NotNull(message = "timeoutSeconds不能为空")
    @Min(value = 1, message = "timeoutSeconds不能小于1")
    @Max(value = 300, message = "timeoutSeconds不能大于300")
    private Integer timeoutSeconds;

    /**
     * 每分钟限流次数。
     */
    @NotNull(message = "rateLimitPerMinute不能为空")
    @Min(value = 1, message = "rateLimitPerMinute不能小于1")
    @Max(value = 10000, message = "rateLimitPerMinute不能大于10000")
    private Integer rateLimitPerMinute;

    @Size(max = 512, message = "备注长度不能超过512位")
    private String remark;

    /**
     * 乐观锁版本号。
     */
    @NotNull(message = "version不能为空")
    private Integer version;
}