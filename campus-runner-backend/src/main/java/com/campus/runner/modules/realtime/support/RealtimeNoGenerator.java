package com.campus.runner.modules.realtime.support;

import com.campus.runner.common.id.SnowflakeIdGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * P05 实时模块业务编号生成器。
 */
@Component
@RequiredArgsConstructor
public class RealtimeNoGenerator {

    private static final String CONVERSATION_PREFIX = "RTC";

    private static final String MESSAGE_PREFIX = "RTM";

    private final SnowflakeIdGenerator snowflakeIdGenerator;

    /**
     * 生成会话编号。
     */
    public String conversationNo() {
        return CONVERSATION_PREFIX + snowflakeIdGenerator.nextId();
    }

    /**
     * 生成消息编号。
     */
    public String messageNo() {
        return MESSAGE_PREFIX + snowflakeIdGenerator.nextId();
    }
}