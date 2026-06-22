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
 * MQ 消费幂等记录实体。
 *
 * 对应表：mq_consume_record
 *
 * 作用：
 * 1. RocketMQ 可能重复投递消息。
 * 2. 消费者必须通过 consume_key 保证同一业务消息不会重复处理。
 * 3. 记录消费成功、失败、次数和失败原因，方便排查。
 */
@Data
@TableName("mq_consume_record")
public class MqConsumeRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String consumerGroup;

    private String topic;

    private String tag;

    private String messageId;

    private String messageKeys;

    /**
     * 消费幂等键。
     *
     * 推荐格式：
     * consumerGroup:topic:keys
     */
    private String consumeKey;

    private String bizType;

    private Long bizId;

    private String bizNo;

    /**
     * 消费状态：0处理中，1成功，2失败。
     */
    private Integer consumeStatus;

    private Integer consumeCount;

    private LocalDateTime firstConsumeTime;

    private LocalDateTime lastConsumeTime;

    private LocalDateTime successTime;

    private String failReason;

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