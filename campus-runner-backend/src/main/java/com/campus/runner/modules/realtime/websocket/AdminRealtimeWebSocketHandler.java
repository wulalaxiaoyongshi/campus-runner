package com.campus.runner.modules.realtime.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/**
 * Admin 后台端 WebSocket Handler。
 */
@Component
public class AdminRealtimeWebSocketHandler
        extends AbstractRealtimeWebSocketHandler {

    public AdminRealtimeWebSocketHandler(
            ObjectMapper objectMapper,
            RealtimeSessionManager realtimeSessionManager,
            RealtimeWsMessageRouter realtimeWsMessageRouter) {

        super(
                objectMapper,
                realtimeSessionManager,
                realtimeWsMessageRouter
        );
    }
}