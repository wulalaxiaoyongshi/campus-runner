package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * P11 后台修改 AI 模型配置 DTO。
 *
 * 对应接口：
 * PUT /admin-api/v1/ai/model-config/{profileCode}
 */
@Data
public class AiModelConfigUpdateDTO {

    /**
     * 前端幂等请求 ID。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 配置名称。
     */
    @NotBlank(message = "配置名称不能为空")
    @Size(max = 128, message = "配置名称长度不能超过128位")
    private String profileName;

    /**
     * 模型供应商：
     * OPENAI、DEEPSEEK、QWEN、DOUBAO、LOCAL。
     */
    @NotBlank(message = "模型供应商不能为空")
    @Size(max = 64, message = "模型供应商长度不能超过64位")
    private String provider;

    /**
     * 聊天模型名称。
     */
    @NotBlank(message = "聊天模型不能为空")
    @Size(max = 128, message = "聊天模型长度不能超过128位")
    private String chatModel;

    /**
     * Embedding 模型名称。
     *
     * RAG 场景需要，普通客服场景可为空。
     */
    @Size(max = 128, message = "Embedding模型长度不能超过128位")
    private String embeddingModel;

    /**
     * 温度参数。
     *
     * 常见范围：
     * 0.0 更稳定
     * 0.7 更发散
     * 2.0 最大
     */
    @NotNull(message = "temperature不能为空")
    @DecimalMin(value = "0.00", message = "temperature不能小于0")
    @DecimalMax(value = "2.00", message = "temperature不能大于2")
    private BigDecimal temperature;

    /**
     * 最大输出 token。
     */
    @NotNull(message = "maxTokens不能为空")
    @Min(value = 1, message = "maxTokens不能小于1")
    @Max(value = 200000, message = "maxTokens不能大于200000")
    private Integer maxTokens;

    /**
     * 超时时间，单位秒。
     */
    @NotNull(message = "timeoutSeconds不能为空")
    @Min(value = 1, message = "timeoutSeconds不能小于1")
    @Max(value = 600, message = "timeoutSeconds不能大于600")
    private Integer timeoutSeconds;

    /**
     * 每日调用额度。
     */
    @NotNull(message = "dailyQuota不能为空")
    @Min(value = 0, message = "dailyQuota不能小于0")
    private Integer dailyQuota;

    /**
     * 每月调用额度。
     */
    @NotNull(message = "monthlyQuota不能为空")
    @Min(value = 0, message = "monthlyQuota不能小于0")
    private Integer monthlyQuota;

    /**
     * 是否启用：0否，1是。
     */
    @NotNull(message = "enabled不能为空")
    private Integer enabled;

    /**
     * 密钥引用名，不是真实 API Key。
     *
     * 示例：
     * OPENAI_API_KEY
     * DEEPSEEK_API_KEY
     */
    @NotBlank(message = "secretRef不能为空")
    @Size(max = 128, message = "secretRef长度不能超过128位")
    private String secretRef;

    @Size(max = 512, message = "备注长度不能超过512位")
    private String remark;

    /**
     * 乐观锁版本号。
     */
    @NotNull(message = "version不能为空")
    private Integer version;
}