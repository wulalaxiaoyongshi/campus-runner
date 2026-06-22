package com.campus.runner.modules.timeout.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Outbox 事件 VO。
 *
 * 当前主要给任务详情内部展示使用。
 */
@Data
@Builder
public class OutboxEventVO {

    private Long eventId;

    private String eventNo;

    private String eventKey;

    private String eventType;

    private String aggregateType;

    private Long aggregateId;

    private String aggregateNo;

    private String mqTopic;

    private String mqTag;

    private String mqKeys;

    private Integer eventStatus;

    private String eventStatusText;

    private LocalDateTime scheduledTime;

    private LocalDateTime publishedTime;

    private Integer retryCount;

    private Integer maxRetryCount;

    private LocalDateTime nextRetryTime;

    private String rocketmqMessageId;

    private String failReason;
}