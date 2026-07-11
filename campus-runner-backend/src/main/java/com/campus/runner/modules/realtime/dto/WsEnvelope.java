package com.campus.runner.modules.realtime.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * WebSocket 统一消息信封。
 *
 * 与接口文档 x-realtime-contracts.envelope 对齐。
 */
@Data
@Builder
public class WsEnvelope<T> {

    /**
     * 事件 ID，通常使用 UUID。
     */
    private String eventId;

    /**
     * 事件类型。
     */
    private String eventType;

    /**
     * 发生时间。
     */
    private LocalDateTime occurredAt;

    /**
     * 链路追踪 ID。
     */
    private String traceId;

    /**
     * 序列号。
     */
    private Long sequence;

    /**
     * 业务数据。
     */
    private T data;
}