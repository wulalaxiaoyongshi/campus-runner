package com.campus.runner.modules.eta.service;

import com.campus.runner.modules.order.entity.CampusOrder;

/**
 * ETA 重算事件服务。
 *
 * 作用：
 * 订单状态变化、跑腿员位置变化时，不直接同步计算 ETA，
 * 而是写入 outbox_event，后续由 Outbox 扫描器投递 MQ，
 * 最终由 EtaOrderRecalculateConsumer 异步重算 ETA。
 */
public interface EtaRecalculateEventService {

    /**
     * 订单创建后触发 ETA 重算。
     */
    void publishOrderCreatedEvent(
            CampusOrder order,
            Long operatorId
    );

    /**
     * 跑腿员接单后触发 ETA 重算。
     */
    void publishOrderAcceptedEvent(
            CampusOrder order,
            Long operatorId
    );

    /**
     * 跑腿员取件后触发 ETA 重算。
     */
    void publishPickedUpEvent(
            CampusOrder order,
            Long operatorId
    );

    /**
     * 跑腿员位置变化后触发 ETA 重算。
     *
     * 这个方法会使用 Redis 锁做限频，
     * 防止位置频繁上报导致 MQ 消息爆炸。
     */
    void publishLocationUpdatedEventIfNecessary(
            CampusOrder order,
            Long operatorId
    );

    /**
     * 手动触发 ETA 重算。
     */
    void publishManualEvent(
            CampusOrder order,
            Long operatorId
    );
}