package com.campus.runner.modules.eta.service;

import com.campus.runner.modules.eta.mq.message.EtaBacktestStartMessage;
import com.campus.runner.modules.eta.mq.message.EtaOrderRecalculateMessage;

/**
 * ETA 异步任务服务。
 *
 * 由 RocketMQ 消费者调用。
 *
 * 主要处理：
 * 1. ETA 回测任务。
 * 2. 订单 ETA 重算任务。
 */
public interface EtaAsyncTaskService {

    /**
     * 执行 ETA 回测任务。
     */
    void executeBacktest(
            EtaBacktestStartMessage message
    );

    /**
     * 执行订单 ETA 重算任务。
     */
    void recalculateOrderEta(
            EtaOrderRecalculateMessage message
    );
}