package com.campus.runner.modules.ai.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 运营 AI 受控指标目录。
 *
 * <p>只保存指标元数据与后端执行器编码，禁止保存和执行任意 SQL。</p>
 */
@Data
@TableName("ops_metric_catalog")
public class OpsMetricCatalog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String metricCode;
    private String metricName;
    private String description;
    private String unit;

    /**
     * 对应后端白名单指标执行器，不是 SQL。
     */
    private String executorCode;

    private String dimensionsJson;
    private String filtersJson;
    private String dataFreshness;
    private String requiredPermission;
    private Integer maxRangeDays;
    private Integer resultScale;
    private Integer enabled;
    private Integer sortNo;
    private Integer version;
    private String remark;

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
