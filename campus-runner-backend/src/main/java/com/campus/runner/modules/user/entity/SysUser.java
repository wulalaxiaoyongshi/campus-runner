package com.campus.runner.modules.user.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小程序用户实体。
 *
 * 对应数据库表：sys_user
 *
 * 表字段来：
 * id、school_id、campus_id、openid、unionid、nickname、avatar_url、phone、
 * real_name、student_no、college、gender、user_status、runner_status、
 * last_login_time、last_login_ip、remark、create_time、update_time、
 * create_user、update_user、deleted
 */
@Data
@TableName("sys_user")
public class SysUser {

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
     * 微信小程序 openid。
     */
    private String openid;

    /**
     * 微信 unionid。
     */
    private String unionid;

    /**
     * 微信昵称。
     */
    private String nickname;

    /**
     * 微信头像 URL。
     */
    private String avatarUrl;

    /**
     * 手机号。
     */
    private String phone;

    /**
     * 真实姓名。
     */
    private String realName;

    /**
     * 学号。
     */
    private String studentNo;

    /**
     * 学院。
     */
    private String college;

    /**
     * 性别：0未知，1男，2女。
     */
    private Integer gender;

    /**
     * 用户状态：0禁用，1正常。
     */
    private Integer userStatus;

    /**
     * 跑腿员状态：0未申请，1审核中，2已认证，3已拒绝，4已冻结。
     */
    private Integer runnerStatus;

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
     * 创建人 ID，0 表示系统。
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    /**
     * 更新人 ID，0 表示系统。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    /**
     * 逻辑删除：0未删除。
     *
     * 注意：
     * 你的字段是 bigint，所以这里使用 Long。
     */
    @TableLogic(value = "0", delval = "1")
    private Long deleted;
}