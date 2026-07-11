package com.campus.runner.modules.realtime.websocket;

import com.campus.runner.modules.realtime.dto.WsEnvelope;
import com.campus.runner.modules.realtime.enums.RealtimeWsEventTypeConstant;
import com.campus.runner.modules.realtime.support.RealtimeWsPrincipal;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;

/**
 * WebSocket Handler 抽象父类。
 *
 * App 和 Admin 共用：
 * 1. 建连注册
 * 2. 断连注销
 * 3. JSON 解析
 * 4. 基础路由
 */
@Slf4j
@RequiredArgsConstructor
public abstract class AbstractRealtimeWebSocketHandler
        extends TextWebSocketHandler {

    private final ObjectMapper objectMapper;

    private final RealtimeSessionManager
            realtimeSessionManager;

    private final RealtimeWsMessageRouter
            realtimeWsMessageRouter;

    @Override
    public void afterConnectionEstablished(
            WebSocketSession session) {

        RealtimeWsPrincipal principal =
                realtimeSessionManager.getPrincipal(session);

        realtimeSessionManager.register(session);

        realtimeSessionManager.sendToSession(
                session,
                RealtimeWsEventTypeConstant.WS_CONNECTED,
                Map.of(
                        "loginType",
                        principal.getLoginType(),
                        "userType",
                        principal.getUserType(),
                        "userId",
                        principal.getUserId(),
                        "displayName",
                        principal.getDisplayName(),
                        "message",
                        "WebSocket连接成功"
                )
        );
    }

    @Override
    protected void handleTextMessage(
            WebSocketSession session,
            TextMessage message) {

        try {
            RealtimeWsPrincipal principal =
                    realtimeSessionManager
                            .getPrincipal(session);

            WsEnvelope<JsonNode> envelope =
                    objectMapper.readValue(
                            message.getPayload(),
                            objectMapper
                                    .getTypeFactory()
                                    .constructParametricType(
                                            WsEnvelope.class,
                                            JsonNode.class
                                    )
                    );

            realtimeWsMessageRouter.route(
                    session,
                    principal,
                    envelope
            );

        } catch (Exception exception) {
            log.warn(
                    "WebSocket消息处理失败, sessionId={}, payload={}",
                    session.getId(),
                    message.getPayload(),
                    exception
            );

            realtimeSessionManager.sendToSession(
                    session,
                    RealtimeWsEventTypeConstant.WS_ERROR,
                    Map.of(
                            "message",
                            "WebSocket消息格式错误或处理失败"
                    )
            );
        }
    }

    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        realtimeSessionManager.unregister(session);
    }

    @Override
    public void handleTransportError(
            WebSocketSession session,
            Throwable exception) {

        log.warn(
                "WebSocket传输异常, sessionId={}",
                session.getId(),
                exception
        );

        realtimeSessionManager.unregister(session);
    }
}