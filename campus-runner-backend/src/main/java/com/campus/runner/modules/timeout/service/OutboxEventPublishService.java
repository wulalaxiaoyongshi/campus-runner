package com.campus.runner.modules.timeout.service;

import com.campus.runner.modules.timeout.vo.OutboxPublishResultVO;

/**
 * Outbox 事件发布服务。
 */
public interface OutboxEventPublishService {

    /**
     * 发布到期可发布的 Outbox 事件。
     *
     * @param limit 单次扫描数量
     * @return 实际处理数量
     */
    int publishDueEvents(
            int limit
    );

    /**
     * 发布单个 Outbox 事件。
     *
     * @param eventId 事件 ID
     * @return 发布结果
     */
    OutboxPublishResultVO publishOne(
            Long eventId
    );
}