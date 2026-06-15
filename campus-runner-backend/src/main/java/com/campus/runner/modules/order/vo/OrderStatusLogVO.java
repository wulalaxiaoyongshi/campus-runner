package com.campus.runner.modules.order.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单状态日志 VO。
 */
@Data
@Builder
public class OrderStatusLogVO {

    private Long logId;

    private Long orderId;

    private String orderNo;

    private Integer fromStatus;

    private String fromStatusText;

    private Integer toStatus;

    private String toStatusText;

    private Integer eventType;

    private String eventTypeText;

    private Integer operatorType;

    private String operatorTypeText;

    private Long operatorId;

    private String operationDesc;

    private String reason;

    private LocalDateTime createTime;
}