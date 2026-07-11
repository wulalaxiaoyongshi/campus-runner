package com.campus.runner.modules.dispatch.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 智能派单配置实体。
 *
 * 对应表：dispatch_config。
 */
@Data
@TableName("dispatch_config")
public class DispatchConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 是否启用智能派单：0否，1是。
     */
    private Integer enabled;

    /**
     * 是否允许自动派单：0否，1是。
     */
    private Integer autoDispatchEnabled;

    /**
     * 是否启用跑腿员订单推荐：0否，1是。
     */
    private Integer recommendEnabled;

    /**
     * 候选跑腿员最大数量。
     */
    private Integer maxCandidateCount;

    /**
     * 最大派单距离，单位米。
     */
    private Integer maxDispatchDistanceMeters;

    /**
     * 派单任务超时时间，单位秒。
     */
    private Integer dispatchTimeoutSeconds;

    /**
     * 推荐列表缓存秒数。
     */
    private Integer recommendCacheSeconds;

    /**
     * 距离权重。
     */
    private BigDecimal distanceWeight;

    /**
     * 评分权重。
     */
    private BigDecimal ratingWeight;

    /**
     * 信用/履约权重。
     */
    private BigDecimal creditWeight;

    /**
     * 活跃度/历史接单权重。
     */
    private BigDecimal activityWeight;

    /**
     * 派单模式：RULE、HYBRID、ML_MODEL。
     */
    private String modelMode;

    /**
     * 当前模型版本。
     */
    private String activeModelVersion;

    /**
     * 乐观锁版本号。
     */
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}