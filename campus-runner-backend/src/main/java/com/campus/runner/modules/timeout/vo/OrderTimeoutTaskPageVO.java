package com.campus.runner.modules.timeout.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单超时任务分页 VO。
 */
@Data
@Builder
public class OrderTimeoutTaskPageVO {

    private Long taskId;

    private String taskNo;

    private String ruleCode;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private Long runnerId;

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

    private String rocketmqTopic;

    private String rocketmqTag;

    private String rocketmqMessageId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}