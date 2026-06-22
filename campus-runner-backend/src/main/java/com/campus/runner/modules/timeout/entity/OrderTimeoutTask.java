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
 * 订单超时任务实体。
 *
 * 对应表：order_timeout_task
 *
 * 作用：
 * 1. 每个需要超时处理的订单生成一条任务。
 * 2. RocketMQ 到点后只负责触发 taskId。
 * 3. 消费者根据 task_status + version 抢占任务。
 * 4. 消费者再二次检查订单状态，决定是否关闭订单。
 */
@Data
@TableName("order_timeout_task")
public class OrderTimeoutTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private String taskNo;

    private String ruleCode;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private Long runnerId;

    /**
     * 创建任务时订单状态。
     */
    private Integer originOrderStatus;

    /**
     * 创建任务时支付状态。
     */
    private Integer originPayStatus;

    /**
     * 创建任务时资金状态。
     */
    private Integer originFundStatus;

    /**
     * 超时时间，单位分钟。
     */
    private Integer timeoutMinutes;

    /**
     * 超时触发时间。
     */
    private LocalDateTime timeoutTime;

    /**
     * 超时动作：1自动关闭订单，2仅告警，3仅记录任务。
     */
    private Integer timeoutAction;

    /**
     * 任务状态：
     * 0待处理，1处理中，2成功，3失败，4死信，5已取消，6已跳过。
     */
    private Integer taskStatus;

    private LocalDateTime processTime;

    private String processResult;

    private String failReason;

    private Integer retryCount;

    private Integer maxRetryCount;

    private LocalDateTime nextRetryTime;

    private Long outboxEventId;

    private String rocketmqMessageId;

    private String rocketmqTopic;

    private String rocketmqTag;

    private Long cancelUser;

    private LocalDateTime cancelTime;

    private String cancelReason;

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