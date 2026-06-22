package com.campus.runner.modules.timeout.service;

import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.entity.OutboxEvent;

/**
 * Outbox 事件创建服务。
 *
 * 用法：
 * 业务事务中调用，例如创建订单事务中：
 *
 * 1. 插入 campus_order
 * 2. 插入 order_status_log
 * 3. 插入 order_timeout_task
 * 4. 插入 outbox_event
 *
 * 这样可以保证业务数据和本地消息同生共死。
 */
public interface OutboxEventCreateService {

    /**
     * 创建或获取已存在的 Outbox 事件。
     *
     * @param command 创建命令
     * @return Outbox 事件
     */
    OutboxEvent createOrGetEvent(
            OutboxEventCreateCommand command
    );
}