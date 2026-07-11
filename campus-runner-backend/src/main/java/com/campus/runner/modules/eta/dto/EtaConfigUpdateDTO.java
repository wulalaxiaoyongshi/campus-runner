package com.campus.runner.modules.eta.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 后台修改 ETA 配置请求。
 *
 * 对应接口：
 * PUT /admin-api/v1/eta/config
 *
 * 企业级重点：
 * 1. version 必填，用于乐观锁。
 * 2. 修改成功后要删除 Redis 配置缓存。
 * 3. 配置属于低频修改、高频读取数据。
 */
@Data
public class EtaConfigUpdateDTO {

    /**
     * 请求 ID。
     *
     * 修改配置也可以做幂等，防止管理员重复点击保存。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64")
    private String requestId;

    /**
     * 是否启用：0禁用，1启用。
     */
    @NotNull(message = "启用状态不能为空")
    private Integer enabled;

    /**
     * ETA 重新计算间隔秒数。
     */
    @NotNull(message = "重新计算间隔不能为空")
    @Min(value = 10, message = "重新计算间隔不能小于10秒")
    @Max(value = 3600, message = "重新计算间隔不能超过3600秒")
    private Integer recalculateIntervalSeconds;

    /**
     * 触发重新计算的位置变化阈值，单位米。
     */
    @NotNull(message = "位置变化阈值不能为空")
    @Min(value = 10, message = "位置变化阈值不能小于10米")
    @Max(value = 5000, message = "位置变化阈值不能超过5000米")
    private Integer locationChangeThresholdMeters;

    /**
     * 兜底取件预计分钟数。
     */
    @NotNull(message = "兜底取件分钟数不能为空")
    @Min(value = 0, message = "兜底取件分钟数不能小于0")
    @Max(value = 180, message = "兜底取件分钟数不能超过180")
    private Integer fallbackPickupMinutes;

    /**
     * 兜底每公里配送分钟数。
     */
    @NotNull(message = "兜底每公里配送分钟数不能为空")
    @DecimalMin(value = "0.01", message = "兜底每公里配送分钟数必须大于0")
    @Digits(integer = 8, fraction = 2, message = "兜底每公里配送分钟数格式不合法")
    private BigDecimal fallbackDeliveryMinutesPerKm;

    /**
     * 模型模式：
     * RULE
     * ML_MODEL
     * HYBRID
     */
    @NotBlank(message = "模型模式不能为空")
    @Size(max = 32, message = "模型模式长度不能超过32")
    private String modelMode;

    /**
     * 当前启用模型版本。
     */
    @NotBlank(message = "模型版本不能为空")
    @Size(max = 64, message = "模型版本长度不能超过64")
    private String activeModelVersion;

    /**
     * 乐观锁版本号。
     */
    @NotNull(message = "版本号不能为空")
    private Integer version;
}