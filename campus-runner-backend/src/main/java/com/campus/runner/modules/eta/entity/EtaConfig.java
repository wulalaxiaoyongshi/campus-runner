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
 * ETA 配置实体。
 *
 * 对应表：eta_config。
 *
 * 业务含义：
 * 后台管理员可以配置 ETA 规则版计算参数。
 * 例如：
 * 1. 默认取件耗时。
 * 2. 每公里配送耗时。
 * 3. 位置变化多少米后重新计算 ETA。
 * 4. 当前启用模型版本。
 */
@Data
@TableName("eta_config")
public class EtaConfig implements Serializable {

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
     * 是否启用：0禁用，1启用。
     */
    private Integer enabled;

    /**
     * ETA 重新计算间隔秒数。
     */
    private Integer recalculateIntervalSeconds;

    /**
     * 触发重新计算的位置变化阈值，单位米。
     */
    private Integer locationChangeThresholdMeters;

    /**
     * 兜底取件预计分钟数。
     */
    private Integer fallbackPickupMinutes;

    /**
     * 兜底每公里配送分钟数。
     */
    private BigDecimal fallbackDeliveryMinutesPerKm;

    /**
     * 模型模式：
     * RULE 规则版
     * ML_MODEL 机器学习模型
     * HYBRID 混合模式
     */
    private String modelMode;

    /**
     * 当前启用模型版本。
     */
    private String activeModelVersion;

    /**
     * 乐观锁版本号。
     */
    private Integer version;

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