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
 * 系统配置实体。
 *
 * 对应数据库表：system_config。
 *
 * 技术点：
 * 1. MyBatis-Plus @TableName 映射表。
 * 2. @TableId 使用数据库自增主键。
 * 3. @TableLogic 使用逻辑删除。
 * 4. createTime/updateTime/createUser/updateUser 支持自动填充。
 */
@Data
@TableName("system_config")
public class SystemConfig implements Serializable {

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
     * 配置键。
     */
    private String configKey;

    /**
     * 配置值。
     */
    private String configValue;

    /**
     * 配置类型：1字符串，2数字，3布尔，4JSON。
     */
    private Integer configType;

    /**
     * 配置分组。
     */
    private String configGroup;

    /**
     * 配置名称。
     */
    private String configName;

    /**
     * 配置说明。
     */
    private String description;

    /**
     * 配置状态：0禁用，1启用。
     */
    private Integer configStatus;

    /**
     * 是否允许后台编辑：0否，1是。
     */
    private Integer editableFlag;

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
     * 逻辑删除：0 未删除。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}