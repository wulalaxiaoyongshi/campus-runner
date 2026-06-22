package com.campus.runner.modules.timeout.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单超时任务创建结果。
 *
 * 这是内部返回对象，主要用于日志、调试、单元测试。
 */
@Data
@Builder
public class OrderTimeoutTaskCreateResultVO {

    private Long taskId;

    private String taskNo;

    private Long orderId;

    private String orderNo;

    private String ruleCode;

    private LocalDateTime timeoutTime;

    private Integer taskStatus;

    private String taskStatusText;

    private Long outboxEventId;

    private String outboxEventNo;

    private Boolean created;

    private Boolean skipped;

    private String skipReason;

    private String message;
}