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
 * 后台管理员实体类。
 *
 * 对应数据库表：admin_user
 *
 * 说明：
 * 1. 该实体类严格按照你当前截图中的 admin_user 表字段生成。
 * 2. password 字段存储的是 BCrypt 加密后的密码，不是明文密码。
 * 3. deleted 字段是 BIGINT 类型，0 表示未删除。
 */
@Data
@TableName("admin_user")
public class AdminUser implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 学校 ID，超级管理员为默认学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID，超级管理员为默认校区 ID。
     */
    private Long campusId;

    /**
     * 管理员用户名。
     */
    private String username;

    /**
     * 登录密码。
     *
     * 注意：
     * 这里存的是 BCrypt 加密后的密码。
     * 不能存明文密码。
     */
    private String password;

    /**
     * 管理员真实姓名。
     */
    private String realName;

    /**
     * 手机号。
     */
    private String phone;

    /**
     * 邮箱。
     */
    private String email;

    /**
     * 管理员状态：0 禁用，1 正常。
     */
    private Integer adminStatus;

    /**
     * 是否超级管理员：0 否，1 是。
     */
    private Integer superAdminFlag;

    /**
     * 最近登录时间。
     */
    private LocalDateTime lastLoginTime;

    /**
     * 最近登录 IP。
     */
    private String lastLoginIp;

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
     *
     * 你的表设计是 BIGINT：
     * 0 表示未删除；
     * 删除后可以写入主键 ID 或时间戳。
     *
     * 当前这里先按 0 未删除处理。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}