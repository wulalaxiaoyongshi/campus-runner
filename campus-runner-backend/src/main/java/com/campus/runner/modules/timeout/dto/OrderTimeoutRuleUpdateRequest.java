package com.campus.runner.modules.timeout.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改订单超时规则请求。
 *
 * 对应接口：
 * PUT /admin-api/v1/order-timeout-rules/{ruleCode}
 */
@Data
public class OrderTimeoutRuleUpdateRequest {

    /**
     * 幂等请求 ID。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 超时时间，单位分钟。
     */
    @NotNull(message = "超时时间不能为空")
    @Min(value = 1, message = "超时时间不能小于1分钟")
    @Max(value = 1440, message = "超时时间不能超过1440分钟")
    private Integer timeoutMinutes;

    /**
     * 超时动作：1自动关闭订单，2仅告警，3仅记录任务。
     */
    @NotNull(message = "超时动作不能为空")
    private Integer timeoutAction;

    /**
     * 规则状态：0禁用，1启用。
     */
    @NotNull(message = "规则状态不能为空")
    private Integer ruleStatus;

    /**
     * 最大重试次数。
     */
    @NotNull(message = "最大重试次数不能为空")
    @Min(value = 0, message = "最大重试次数不能小于0")
    @Max(value = 20, message = "最大重试次数不能超过20")
    private Integer maxRetryCount;

    /**
     * RocketMQ Topic。
     *
     * 第一版可以不改，但保留给管理员配置。
     */
    @Size(max = 128, message = "Topic长度不能超过128位")
    private String mqTopic;

    /**
     * RocketMQ Tag。
     */
    @Size(max = 128, message = "Tag长度不能超过128位")
    private String mqTag;

    /**
     * 备注。
     */
    @Size(max = 255, message = "备注长度不能超过255位")
    private String remark;
}