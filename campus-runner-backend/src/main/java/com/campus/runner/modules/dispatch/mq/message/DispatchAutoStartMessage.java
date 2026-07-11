package com.campus.runner.modules.dispatch.mq.message;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 自动派单 MQ 消息。
 *
 * 消息来源：
 * 1. AdminDispatchServiceImpl 创建 dispatch_task。
 * 2. DispatchOutboxEventWriter 写 outbox_event。
 * 3. 通用 Outbox 扫描器发送 RocketMQ。
 * 4. DispatchAutoConsumer 消费该消息。
 */
@Data
public class DispatchAutoStartMessage {

    /**
     * Outbox 事件编号。
     */
    private String eventId;

    /**
     * 派单任务 ID。
     */
    private Long taskId;

    /**
     * 派单任务编号。
     */
    private String taskNo;

    /**
     * 订单 ID。
     */
    private Long orderId;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 操作人。
     */
    private Long operatorId;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 请求 ID。
     */
    private String requestId;

    /**
     * 触发时间。
     */
    private LocalDateTime triggerTime;
}