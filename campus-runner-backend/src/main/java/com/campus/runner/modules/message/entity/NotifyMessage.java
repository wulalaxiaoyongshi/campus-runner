package com.campus.runner.modules.message.entity;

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
 * 站内消息实体。
 *
 * 对应数据库表：notify_message。
 *
 * 业务说明：
 * 1. 消息可以发送给小程序用户或管理员；
 * 2. 消息可以关联订单、跑腿员申请、提现、投诉等业务；
 * 3. readStatus 只允许从未读变为已读，不允许恢复为未读；
 * 4. 消息原则上不提供用户端删除接口。
 */
@Data
@TableName("notify_message")
public class NotifyMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 消息主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 消息所属学校 ID。
     */
    private Long schoolId;

    /**
     * 消息所属校区 ID。
     */
    private Long campusId;

    /**
     * 接收人 ID。
     *
     * receiverType = 1 时表示 sys_user.id；
     * receiverType = 2 时表示 admin_user.id。
     */
    private Long receiverId;

    /**
     * 接收人类型：
     * 1 小程序用户
     * 2 管理员
     */
    private Integer receiverType;

    /**
     * 消息类型：
     * 1 订单消息
     * 2 审核消息
     * 3 提现消息
     * 4 投诉消息
     * 5 系统消息
     */
    private Integer messageType;

    /**
     * 消息标题。
     */
    private String messageTitle;

    /**
     * 消息内容。
     */
    private String messageContent;

    /**
     * 关联业务类型：
     * 0 无业务
     * 1 订单
     * 2 跑腿员申请
     * 3 提现
     * 4 投诉
     */
    private Integer bizType;

    /**
     * 关联业务数据 ID。
     */
    private Long bizId;

    /**
     * 关联业务编号。
     */
    private String bizNo;

    /**
     * 阅读状态：
     * 0 未读
     * 1 已读
     */
    private Integer readStatus;

    /**
     * 首次阅读时间。
     *
     * 重复标记已读时不能覆盖该字段。
     */
    private LocalDateTime readTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    /**
     * 逻辑删除字段。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}