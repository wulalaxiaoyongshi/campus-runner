package com.campus.runner.modules.realtime.service;

import com.campus.runner.modules.realtime.dto.WebSocketTicketRequest;
import com.campus.runner.modules.realtime.support.RealtimeWsTicketPayload;
import com.campus.runner.modules.realtime.vo.WebSocketTicketVO;

/**
 * WebSocket 一次性 ticket 服务。
 */
public interface RealtimeWebSocketTicketService {

    /**
     * App 端签发 WebSocket ticket。
     */
    WebSocketTicketVO createAppTicket(
            WebSocketTicketRequest request
    );

    /**
     * Admin 端签发 WebSocket ticket。
     */
    WebSocketTicketVO createAdminTicket(
            WebSocketTicketRequest request
    );

    /**
     * 握手时消费 ticket。
     *
     * 成功后 Redis 中删除该 ticket。
     */
    RealtimeWsTicketPayload consumeTicket(
            String ticket,
            String expectedLoginType
    );
}