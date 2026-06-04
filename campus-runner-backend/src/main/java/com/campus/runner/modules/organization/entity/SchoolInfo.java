package com.campus.runner.modules.organization.entity;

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
 * 学校信息实体。
 *
 * 对应数据库表：school_info。
 *
 * 技术点：
 * 1. MyBatis-Plus @TableName 映射数据库表。
 * 2. @TableId 指定主键策略。
 * 3. @TableLogic 启用逻辑删除。
 * 4. @TableField(fill = ...) 配合你的 MybatisPlusMetaObjectHandler 自动填充。
 */
@Data
@TableName("school_info")
public class SchoolInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 学校编码。
     *
     * 业务规则：
     * 1. 创建后不建议修改。
     * 2. 当前 5 个接口不提供修改 schoolCode。
     */
    private String schoolCode;

    /**
     * 学校名称。
     */
    private String schoolName;

    /**
     * 学校 Logo。
     *
     * 当前接口文档没有提供修改该字段。
     */
    private String schoolLogo;

    /**
     * 省份。
     */
    private String province;

    /**
     * 城市。
     */
    private String city;

    /**
     * 学校详细地址。
     */
    private String addressDetail;

    /**
     * 学校状态：0 禁用，1 启用。
     */
    private Integer schoolStatus;

    /**
     * 备注。
     *
     * 当前接口文档没有提供修改该字段。
     */
    private String remark;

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
     * 逻辑删除：0 未删除，删除后写入时间戳。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}