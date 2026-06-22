package com.campus.runner.modules.timeout.mq;

import lombok.Builder;
import lombok.Data;

/**
 * 延时消息发送结果。
 */
@Data
@Builder
public class DelayMessageSendResult {

    /**
     * RocketMQ 消息 ID。
     */
    private String messageId;

    /**
     * 发送状态。
     */
    private String sendStatus;

    /**
     * 目标 Topic。
     */
    private String topic;

    /**
     * 目标 Tag。
     */
    private String tag;

    /**
     * 消息 Keys。
     */
    private String keys;
}