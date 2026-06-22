package com.campus.runner.modules.timeout.entity;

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
 * Outbox 本地消息表实体。
 *
 * 对应表：outbox_event
 *
 * 作用：
 * 1. 在业务事务内先保存本地消息。
 * 2. 事务提交后再由定时任务发布到 RocketMQ。
 * 3. 避免“数据库成功、MQ发送失败”导致业务和消息不一致。
 *
 * 企业级原则：
 * MQ 只负责通知，数据库 outbox_event 才是消息是否发布成功的最终记录。
 */
@Data
@TableName("outbox_event")
public class OutboxEvent implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 事件编号。
     */
    private String eventNo;

    /**
     * 事件幂等键。
     *
     * 示例：
     * ORDER_TIMEOUT_TASK:1
     */
    private String eventKey;

    /**
     * 事件类型。
     *
     * 示例：
     * ORDER_TIMEOUT_CREATED
     */
    private String eventType;

    /**
     * 聚合类型。
     *
     * 示例：
     * ORDER、ORDER_TIMEOUT_TASK。
     */
    private String aggregateType;

    /**
     * 聚合 ID。
     */
    private Long aggregateId;

    /**
     * 聚合业务编号。
     */
    private String aggregateNo;

    /**
     * RocketMQ Topic。
     */
    private String mqTopic;

    /**
     * RocketMQ Tag。
     */
    private String mqTag;

    /**
     * RocketMQ Keys。
     */
    private String mqKeys;

    /**
     * JSON 事件载荷。
     *
     * 当前用 String 接收数据库 json 字段，避免额外 TypeHandler。
     */
    private String eventPayload;

    /**
     * 事件状态：
     * 0待发布，1已发布，2发布失败，3死信，4已取消。
     */
    private Integer eventStatus;

    /**
     * 期望投递时间。
     */
    private LocalDateTime scheduledTime;

    /**
     * 实际发布时间。
     */
    private LocalDateTime publishedTime;

    /**
     * 发布重试次数。
     */
    private Integer retryCount;

    /**
     * 最大发布重试次数。
     */
    private Integer maxRetryCount;

    /**
     * 下一次重试时间。
     */
    private LocalDateTime nextRetryTime;

    /**
     * RocketMQ 返回的消息 ID。
     */
    private String rocketmqMessageId;

    /**
     * 失败原因。
     */
    private String failReason;

    /**
     * 乐观锁版本号。
     */
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}