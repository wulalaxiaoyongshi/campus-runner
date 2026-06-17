package com.campus.runner.modules.log.entity;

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
 * 登录日志实体。
 *
 * 对应数据库表：login_log。
 */
@Data
@TableName("login_log")
public class LoginLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 登录日志 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 登录用户 ID。
     *
     * 登录失败且无法识别账号时可以为空。
     */
    private Long loginUserId;

    /**
     * 登录用户类型：
     * 1 小程序用户
     * 2 管理员
     */
    private Integer loginUserType;

    /**
     * 登录账号。
     *
     * 小程序应保存 OpenID 脱敏值；
     * 管理员保存用户名。
     */
    private String loginAccount;

    /**
     * 登录 IP。
     */
    private String loginIp;

    /**
     * 登录设备信息。
     */
    private String loginDevice;

    /**
     * User-Agent。
     */
    private String userAgent;

    /**
     * 登录状态：
     * 0 失败
     * 1 成功
     */
    private Integer loginStatus;

    /**
     * 登录失败原因。
     */
    private String failReason;

    /**
     * 链路追踪 ID。
     */
    private String traceId;

    /**
     * 登录时间。
     */
    private LocalDateTime loginTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    /**
     * 登录日志原则上不建议删除。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}