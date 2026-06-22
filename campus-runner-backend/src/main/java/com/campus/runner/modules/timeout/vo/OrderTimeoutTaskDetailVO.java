package com.campus.runner.modules.timeout.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单超时任务详情 VO。
 */
@Data
@Builder
public class OrderTimeoutTaskDetailVO {

    private Long taskId;

    private Long schoolId;

    private Long campusId;

    private String taskNo;

    private String ruleCode;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private Long runnerId;

    private Integer originOrderStatus;

    private String originOrderStatusText;

    private Integer originPayStatus;

    private String originPayStatusText;

    private Integer originFundStatus;

    private String originFundStatusText;

    private Integer timeoutMinutes;

    private LocalDateTime timeoutTime;

    private Integer timeoutAction;

    private String timeoutActionText;

    private Integer taskStatus;

    private String taskStatusText;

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

    private Integer version;
    /**
     * 关联的 Outbox 事件。
     */
    private OutboxEventVO outboxEvent;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}