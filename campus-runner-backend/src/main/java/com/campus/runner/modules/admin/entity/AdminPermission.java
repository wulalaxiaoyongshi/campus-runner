package com.campus.runner.modules.admin.entity;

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
 * 后台权限实体类。
 *
 * 对应数据库表：admin_permission。
 *
 * 作用：
 * 1. 承载菜单、按钮、接口权限数据。
 * 2. 查询权限树和分配角色权限时使用。
 */
@Data
@TableName("admin_permission")
public class AdminPermission implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 权限编码。
     */
    private String permissionCode;

    /**
     * 权限名称。
     */
    private String permissionName;

    /**
     * 权限类型。
     *
     * 1 菜单。
     * 2 按钮。
     * 3 接口。
     */
    private Integer permissionType;

    /**
     * 父权限 ID。
     *
     * 0 表示顶级权限。
     */
    private Long parentId;

    /**
     * 前端路由路径。
     */
    private String path;

    /**
     * 前端组件路径。
     */
    private String component;

    /**
     * 菜单图标。
     */
    private String icon;

    /**
     * 排序号。
     */
    private Integer sortNo;

    /**
     * 权限状态。
     *
     * 0 表示禁用。
     * 1 表示启用。
     */
    private Integer permissionStatus;

    /**
     * 备注。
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