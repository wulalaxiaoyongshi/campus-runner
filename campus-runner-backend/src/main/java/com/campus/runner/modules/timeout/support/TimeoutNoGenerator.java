package com.campus.runner.modules.timeout.support;

import com.campus.runner.common.id.SnowflakeIdGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * P02 编号生成器。
 *
 * 说明：
 * 1. 雪花算法生成 Long。
 * 2. 业务编号再加前缀。
 * 3. 不直接暴露纯雪花 ID 给业务表。
 */
@Component
@RequiredArgsConstructor
public class TimeoutNoGenerator {

    private static final String OUTBOX_EVENT_PREFIX = "EVT";

    private static final String ORDER_TIMEOUT_TASK_PREFIX = "OTT";

    private final SnowflakeIdGenerator snowflakeIdGenerator;

    /**
     * Outbox 事件编号。
     */
    public String outboxEventNo() {
        return OUTBOX_EVENT_PREFIX + snowflakeIdGenerator.nextId();
    }

    /**
     * 订单超时任务编号。
     */
    public String orderTimeoutTaskNo() {
        return ORDER_TIMEOUT_TASK_PREFIX + snowflakeIdGenerator.nextId();
    }
}