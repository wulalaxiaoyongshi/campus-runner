package com.campus.runner.modules.eta.entity;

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
 * ETA 模型指标实体。
 *
 * 对应表：eta_model_metric。
 *
 * 业务含义：
 * 保存 ETA 模型或规则算法的效果指标。
 *
 * 例如：
 * 1. 平均绝对误差 MAE。
 * 2. 均方根误差 RMSE。
 * 3. 10分钟内准确率。
 * 4. P50/P90 误差。
 */
@Data
@TableName("eta_model_metric")
public class EtaModelMetric implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 模型版本。
     */
    private String modelVersion;

    /**
     * 样本数量。
     */
    private Long sampleCount;

    /**
     * 平均绝对误差分钟数。
     */
    private BigDecimal maeMinutes;

    /**
     * 均方根误差分钟数。
     */
    private BigDecimal rmseMinutes;

    /**
     * 10分钟内准确率。
     */
    @TableField("within_10_minutes_rate")
    private BigDecimal within10MinutesRate;

    /**
     * P50 误差分钟数。
     */
    private BigDecimal p50ErrorMinutes;

    /**
     * P90 误差分钟数。
     */
    private BigDecimal p90ErrorMinutes;

    /**
     * 指标统计开始时间。
     */
    private LocalDateTime periodStart;

    /**
     * 指标统计结束时间。
     */
    private LocalDateTime periodEnd;

    /**
     * 来源回测任务 ID。
     */
    private Long sourceJobId;

    /**
     * 创建时间。
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 创建人 ID。
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    /**
     * 更新人 ID。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    /**
     * 逻辑删除。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}