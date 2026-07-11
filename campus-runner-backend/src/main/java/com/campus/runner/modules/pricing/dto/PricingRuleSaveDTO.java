package com.campus.runner.modules.pricing.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 新增或修改定价规则请求。
 *
 * POST /admin-api/v1/pricing/rules
 * PUT  /admin-api/v1/pricing/rules/{ruleId}
 *
 * 注意：
 * 1. 新增时 requestId 必填，用于幂等。
 * 2. 修改时 version 必填，用于乐观锁。
 * 3. conditionJson 必须是后端可解释的受控 JSON，不允许 SQL、JS、SpEL。
 */
@Data
public class PricingRuleSaveDTO {

    /**
     * 客户端幂等请求 ID。
     *
     * 新增规则时必填。
     * 修改规则时可以不使用幂等，但仍建议前端传。
     */
    @Size(max = 64, message = "requestId 长度不能超过 64")
    private String requestId;

    /**
     * 规则编码。
     *
     * 示例：
     * BASE_FEE_DEFAULT
     * DISTANCE_FEE_DEFAULT
     * NIGHT_SURCHARGE
     */
    @NotBlank(message = "规则编码不能为空")
    @Size(max = 64, message = "规则编码长度不能超过 64")
    private String ruleCode;

    /**
     * 规则名称。
     */
    @NotBlank(message = "规则名称不能为空")
    @Size(max = 128, message = "规则名称长度不能超过 128")
    private String ruleName;

    /**
     * 规则类型：
     * 1基础价，2距离加价，3时间加价，4重量加价，5分类加价，6优惠。
     */
    @NotNull(message = "规则类型不能为空")
    private Integer ruleType;

    /**
     * 优先级。
     *
     * 数字越小，越先执行。
     */
    @NotNull(message = "优先级不能为空")
    @Min(value = 1, message = "优先级必须大于等于 1")
    @Max(value = 9999, message = "优先级不能超过 9999")
    private Integer priority;

    /**
     * 条件 JSON。
     *
     * 示例：
     * {
     *   "field": "distanceMeters",
     *   "op": "GT",
     *   "value": 1000
     * }
     *
     * 空或 null 表示无条件，永远生效。
     */
    @Size(max = 4096, message = "条件 JSON 长度不能超过 4096")
    private String conditionJson;

    /**
     * 计算方式：
     * 1固定金额，2每公里，3每公斤，4百分比。
     */
    @NotNull(message = "计算方式不能为空")
    private Integer calculationType;

    /**
     * 计算值。
     *
     * 固定金额：3.00 表示 3 元。
     * 每公里：1.00 表示每公里 1 元。
     * 百分比：0.1000 表示 10%。
     */
    @NotNull(message = "计算值不能为空")
    @DecimalMin(value = "0.0000", message = "计算值不能小于 0")
    @Digits(integer = 14, fraction = 4, message = "计算值格式不合法")
    private BigDecimal calculationValue;

    /**
     * 最低金额限制。
     */
    @DecimalMin(value = "0.00", message = "最低金额不能小于 0")
    @Digits(integer = 16, fraction = 2, message = "最低金额格式不合法")
    private BigDecimal minAmount;

    /**
     * 最高金额限制。
     */
    @DecimalMin(value = "0.00", message = "最高金额不能小于 0")
    @Digits(integer = 16, fraction = 2, message = "最高金额格式不合法")
    private BigDecimal maxAmount;

    /**
     * 是否启用：0禁用，1启用。
     */
    @NotNull(message = "启用状态不能为空")
    private Integer enabled;

    /**
     * 生效开始时间。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectiveStartTime;

    /**
     * 生效结束时间。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectiveEndTime;

    /**
     * 规则说明。
     */
    @Size(max = 512, message = "规则说明长度不能超过 512")
    private String description;

    /**
     * 乐观锁版本号。
     *
     * 修改规则时必填。
     */
    private Integer version;
}