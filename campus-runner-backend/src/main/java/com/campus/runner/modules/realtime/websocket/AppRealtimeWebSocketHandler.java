package com.campus.runner.modules.realtime.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/**
 * App 小程序端 WebSocket Handler。
 */
@Component
public class AppRealtimeWebSocketHandler
        extends AbstractRealtimeWebSocketHandler {

    public AppRealtimeWebSocketHandler(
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