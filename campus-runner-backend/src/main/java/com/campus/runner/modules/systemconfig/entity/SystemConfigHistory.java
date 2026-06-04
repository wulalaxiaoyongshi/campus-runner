package com.campus.runner.modules.systemconfig.entity;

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
 * 系统配置变更历史实体。
 *
 * 对应数据库表：system_config_history。
 *
 * 说明：
 * 1. 配置历史原则上不建议删除。
 * 2. 每次后台修改系统配置时必须写入一条历史记录。
 */
@Data
@TableName("system_config_history")
public class SystemConfigHistory implements Serializable {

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
     * 配置 ID。
     */
    private Long configId;

    /**
     * 配置键。
     */
    private String configKey;

    /**
     * 修改前配置值。
     */
    private String oldValue;

    /**
     * 修改后配置值。
     */
    private String newValue;

    /**
     * 修改原因。
     */
    private String changeReason;

    /**
     * 操作人 ID。
     */
    private Long operatorId;

    /**
     * 操作人名称。
     */
    private String operatorName;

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