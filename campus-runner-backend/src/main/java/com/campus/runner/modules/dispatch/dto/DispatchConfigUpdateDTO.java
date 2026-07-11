package com.campus.runner.modules.dispatch.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 修改智能派单配置请求。
 *
 * 对应接口：
 * PUT /admin-api/v1/dispatch/config
 */
@Data
public class DispatchConfigUpdateDTO {

    /**
     * 幂等请求 ID。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64")
    private String requestId;

    /**
     * 是否启用智能派单：0否，1是。
     */
    @NotNull(message = "enabled不能为空")
    private Integer enabled;

    /**
     * 是否启用自动派单：0否，1是。
     */
    @NotNull(message = "autoDispatchEnabled不能为空")
    private Integer autoDispatchEnabled;

    /**
     * 是否启用订单推荐：0否，1是。
     */
    @NotNull(message = "recommendEnabled不能为空")
    private Integer recommendEnabled;

    /**
     * 候选跑腿员最大数量。
     */
    @NotNull(message = "maxCandidateCount不能为空")
    @Min(value = 1, message = "候选人数不能小于1")
    @Max(value = 100, message = "候选人数不能超过100")
    private Integer maxCandidateCount;

    /**
     * 最大派单距离，单位米。
     */
    @NotNull(message = "maxDispatchDistanceMeters不能为空")
    @Min(value = 100, message = "最大派单距离不能小于100米")
    @Max(value = 20000, message = "最大派单距离不能超过20000米")
    private Integer maxDispatchDistanceMeters;

    /**
     * 派单任务超时时间。
     */
    @NotNull(message = "dispatchTimeoutSeconds不能为空")
    @Min(value = 10, message = "派单超时时间不能小于10秒")
    @Max(value = 3600, message = "派单超时时间不能超过3600秒")
    private Integer dispatchTimeoutSeconds;

    /**
     * 推荐缓存秒数。
     */
    @NotNull(message = "recommendCacheSeconds不能为空")
    @Min(value = 10, message = "推荐缓存时间不能小于10秒")
    @Max(value = 3600, message = "推荐缓存时间不能超过3600秒")
    private Integer recommendCacheSeconds;

    /**
     * 距离权重。
     */
    @NotNull(message = "distanceWeight不能为空")
    @DecimalMin(value = "0.0000", message = "距离权重不能小于0")
    private BigDecimal distanceWeight;

    /**
     * 评分权重。
     */
    @NotNull(message = "ratingWeight不能为空")
    @DecimalMin(value = "0.0000", message = "评分权重不能小于0")
    private BigDecimal ratingWeight;

    /**
     * 信用/履约权重。
     */
    @NotNull(message = "creditWeight不能为空")
    @DecimalMin(value = "0.0000", message = "信用权重不能小于0")
    private BigDecimal creditWeight;

    /**
     * 活跃度权重。
     */
    @NotNull(message = "activityWeight不能为空")
    @DecimalMin(value = "0.0000", message = "活跃度权重不能小于0")
    private BigDecimal activityWeight;

    /**
     * 模型模式：RULE、HYBRID、ML_MODEL。
     */
    @NotBlank(message = "modelMode不能为空")
    @Size(max = 32, message = "modelMode长度不能超过32")
    private String modelMode;

    /**
     * 当前模型版本。
     */
    @NotBlank(message = "activeModelVersion不能为空")
    @Size(max = 64, message = "activeModelVersion长度不能超过64")
    private String activeModelVersion;

    /**
     * 乐观锁版本号。
     */
    @NotNull(message = "version不能为空")
    private Integer version;
}