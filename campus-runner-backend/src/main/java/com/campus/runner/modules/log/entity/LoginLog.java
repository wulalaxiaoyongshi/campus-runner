package com.campus.runner.modules.log.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 登录日志实体类。
 *
 * 对应数据库表：login_log
 *
 * 说明：
 * 1. 该实体类严格适配你当前截图里的 login_log 表结构。
 * 2. 数据库字段 fail_reason 对应 Java 字段 failReason。
 * 3. 登录日志表一般不建议物理删除，所以 deleted 保留逻辑删除字段。
 */
@Data
@TableName("login_log")
public class LoginLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 登录用户 ID。
     * 登录失败时可以为空。
     */
    private Long loginUserId;

    /**
     * 登录用户类型：
     * 1 小程序用户；
     * 2 管理员。
     */
    private Integer loginUserType;

    /**
     * 登录账号。
     * 小程序可记录 openid 脱敏值；
     * 管理员记录 username。
     */
    private String loginAccount;

    /**
     * 登录 IP。
     */
    private String loginIp;

    /**
     * 登录设备信息。
     *
     * 例如：
     * PC_ADMIN
     * WECHAT_MINIAPP
     */
    private String loginDevice;

    /**
     * User-Agent 信息。
     */
    private String userAgent;

    /**
     * 登录状态：
     * 0 失败；
     * 1 成功。
     */
    private Integer loginStatus;

    /**
     * 失败原因。
     *
     * 注意：
     * 数据库字段是 fail_reason，
     * Java 字段必须写 failReason，
     * 不能写 failureReason。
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
     * 逻辑删除：
     * 0 未删除；
     * 删除后写入时间戳。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}