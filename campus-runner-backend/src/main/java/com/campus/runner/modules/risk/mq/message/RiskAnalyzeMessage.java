package com.campus.runner.modules.risk.mq.message;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P09 风控异步分析 MQ 消息。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskAnalyzeMessage {

    /**
     * 消息来源：
     * DEVICE_CONTEXT
     * ORDER
     * PAYMENT
     * COMPLAINT
     */
    private String sourceType;

    /**
     * 触发事件类型。
     *
     * 例如：
     * DEVICE_CONTEXT_REPORTED
     * ORDER_CANCELLED
     * REFUND_CREATED
     * COMPLAINT_CREATED
     */
    private String triggerEventType;

    private Long schoolId;

    private Long campusId;

    private Long userId;

    private Long runnerId;

    private Long orderId;

    private String orderNo;

    private Long paymentId;

    private Long refundId;

    private Long complaintId;

    private Long deviceContextId;

    private String deviceFingerprint;

    private String clientIp;

    private LocalDateTime occurTime;

    /**
     * 附加业务快照 JSON。
     */
    private String payloadJson;
}