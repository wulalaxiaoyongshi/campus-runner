package com.campus.runner.modules.eta.mq.message;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 订单 ETA 重新计算消息。
 *
 * 发送时机：
 * 1. 订单创建。
 * 2. 跑腿员接单。
 * 3. 跑腿员取件。
 * 4. 跑腿员位置变化超过阈值。
 *
 * 为什么用 MQ：
 * ETA 是订单的派生信息。
 * 订单状态流转是主链路，不能因为 ETA 计算失败导致接单/取件失败。
 */
@Data
public class EtaOrderRecalculateMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 事件 ID。
     *
     * 用于消费者幂等。
     */
    private String eventId;

    /**
     * 订单 ID。
     */
    private Long orderId;

    /**
     * 触发类型。
     *
     * 例如：
     * ORDER_CREATED、ORDER_ACCEPTED、PICKED_UP、LOCATION_UPDATED、MANUAL。
     */
    private String triggerType;

    /**
     * 操作人 ID。
     */
    private Long operatorId;
}