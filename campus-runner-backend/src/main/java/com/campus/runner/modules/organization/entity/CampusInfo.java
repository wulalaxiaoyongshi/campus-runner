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
 * 校区信息实体。
 *
 * 对应数据库表：campus_info。
 */
@Data
@TableName("campus_info")
public class CampusInfo implements Serializable {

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
     * 校区编码。
     *
     * 业务规则：
     * 1. 当前接口文档不允许修改 campusCode。
     * 2. campusCode 与 schoolId 组成唯一索引。
     */
    private String campusCode;

    /**
     * 校区名称。
     */
    private String campusName;

    /**
     * 校区详细地址。
     */
    private String addressDetail;

    /**
     * 校区状态：0 禁用，1 启用。
     */
    private Integer campusStatus;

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
     * 逻辑删除字段。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}