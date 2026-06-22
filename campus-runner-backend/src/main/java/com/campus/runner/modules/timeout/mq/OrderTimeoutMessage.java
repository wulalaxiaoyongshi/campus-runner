package com.campus.runner.modules.timeout.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 订单超时 RocketMQ 消息体。
 *
 * RocketMQ 到点投递后，消费者只拿 taskId 去数据库查询任务。
 *
 * 注意：
 * 1. 消息里可以带订单快照，但不能直接相信消息里的状态。
 * 2. 是否关闭订单必须二次查询 campus_order。
 * 3. taskId 是真正的业务入口。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderTimeoutMessage {

    /**
     * 超时任务 ID。
     */
    private Long taskId;

    /**
     * 超时任务编号。
     */
    private String taskNo;

    /**
     * 规则编码。
     */
    private String ruleCode;

    /**
     * 订单 ID。
     */
    private Long orderId;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 用户 ID。
     */
    private Long userId;

    /**
     * 超时触发时间。
     */
    private LocalDateTime timeoutTime;

    /**
     * 超时动作。
     */
    private Integer timeoutAction;
}