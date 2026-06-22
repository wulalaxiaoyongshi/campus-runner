package com.campus.runner.modules.timeout.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Outbox 发布结果 VO。
 */
@Data
@Builder
public class OutboxPublishResultVO {

    private Long eventId;

    private String eventNo;

    private String eventKey;

    private Integer eventStatus;

    private String eventStatusText;

    private String rocketmqMessageId;

    private Integer retryCount;

    private String failReason;

    private LocalDateTime publishedTime;

    private String message;
}