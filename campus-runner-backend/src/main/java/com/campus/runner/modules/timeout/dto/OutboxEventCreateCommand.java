package com.campus.runner.modules.timeout.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * Outbox 事件创建命令。
 *
 * 注意：
 * 1. 这是内部命令对象，不是前端请求 DTO。
 * 2. 必须在业务事务内调用。
 * 3. payload 可以传对象，也可以传 JSON 字符串。
 */
@Data
public class OutboxEventCreateCommand {

    private Long schoolId;

    private Long campusId;

    /**
     * 事件幂等键。
     *
     * 示例：
     * ORDER_TIMEOUT_TASK:1
     */
    private String eventKey;

    private String eventType;

    private String aggregateType;

    private Long aggregateId;

    private String aggregateNo;

    private String mqTopic;

    private String mqTag;

    private String mqKeys;

    /**
     * 消息体。
     *
     * 可以是 OrderTimeoutMessage，也可以是 JSON 字符串。
     */
    private Object payload;

    /**
     * 指定投递时间。
     */
    private LocalDateTime scheduledTime;

    private Integer maxRetryCount;

    private Long operatorId;
}