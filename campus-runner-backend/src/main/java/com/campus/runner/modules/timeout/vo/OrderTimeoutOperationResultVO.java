package com.campus.runner.modules.timeout.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单超时任务后台操作结果 VO。
 */
@Data
@Builder
public class OrderTimeoutOperationResultVO {

    private Long taskId;

    private String taskNo;

    private Long orderId;

    private String orderNo;

    private Integer taskStatus;

    private String taskStatusText;

    private Integer version;

    private LocalDateTime operationTime;

    private String message;
}