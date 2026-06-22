package com.campus.runner.modules.timeout.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单超时消息消费结果。
 *
 * 说明：
 * 1. 这是内部结果对象，不直接返回给前端。
 * 2. 用于日志、排查、后续测试。
 */
@Data
@Builder
public class OrderTimeoutConsumeResultVO {

    /**
     * 是否处理成功。
     */
    private Boolean success;

    /**
     * 是否跳过。
     *
     * 例如：
     * 订单已经支付、订单已取消、任务已成功处理。
     */
    private Boolean skipped;

    /**
     * 是否关闭了订单。
     */
    private Boolean orderClosed;

    private Long taskId;

    private String taskNo;

    private Long orderId;

    private String orderNo;

    private Integer taskStatus;

    private String taskStatusText;

    private Integer orderStatus;

    private String orderStatusText;

    private String consumeKey;

    private String messageId;

    private String messageKeys;

    private LocalDateTime consumeTime;

    private String message;
}