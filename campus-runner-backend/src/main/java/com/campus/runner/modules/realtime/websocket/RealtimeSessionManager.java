package com.campus.runner.modules.realtime.websocket;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.realtime.dto.WsEnvelope;
import com.campus.runner.modules.realtime.support.RealtimeWsPrincipal;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket Session 管理器。
 *
 * 当前第一版是单实例内存管理：
 * 1. sessionId -> session
 * 2. userKey -> sessionIds
 * 3. orderId -> sessionIds
 *
 * 多实例部署时，需要增加 Redis Pub/Sub 或 MQ 做跨节点推送。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RealtimeSessionManager {

    private final ObjectMapper objectMapper;

    private final Map<String, WebSocketSession> sessionMap =
            new ConcurrentHashMap<>();

    private final Map<String, Set<String>> userSessionMap =
            new ConcurrentHashMap<>();

    private final Map<Long, Set<String>> orderSubscribeMap =
            new ConcurrentHashMap<>();

    public void register(WebSocketSession session) {

        RealtimeWsPrincipal principal =
                getPrincipal(session);

        sessionMap.put(
                session.getId(),
                session
        );

        userSessionMap
                .computeIfAbsent(
                        userKey(principal),
                        key -> ConcurrentHashMap.newKeySet()
                )
                .add(session.getId());

        log.info(
                "WebSocket connected, sessionId={}, userType={}, userId={}",
                session.getId(),
                principal.getUserType(),
                principal.getUserId()
        );
    }

    public void unregister(WebSocketSession session) {

        if (session == null) {
            return;
        }

        sessionMap.remove(
                session.getId()
        );

        RealtimeWsPrincipal principal =
                getPrincipalQuietly(session);

        if (principal != null) {
            Set<String> sessions =
                    userSessionMap.get(
                            userKey(principal)
                    );

            if (sessions != null) {
                sessions.remove(session.getId());

                if (sessions.isEmpty()) {
                    userSessionMap.remove(
                            userKey(principal)
                    );
                }
            }
        }

        orderSubscribeMap
                .values()
                .forEach(set -> set.remove(session.getId()));

        log.info(
                "WebSocket disconnected, sessionId={}",
                session.getId()
        );
    }

    public void subscribeOrder(
            WebSocketSession session,
            Long orderId) {

        if (orderId == null || orderId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订阅订单ID不合法"
            );
        }

        orderSubscribeMap
                .computeIfAbsent(
                        orderId,
                        key -> ConcurrentHashMap.newKeySet()
                )
                .add(session.getId());
    }

    public void sendToSession(
            WebSocketSession session,
            String eventType,
            Object data) {

        WsEnvelope<Object> envelope =
                WsEnvelope.builder()
                        .eventId(UUID.randomUUID().toString())
                        .eventType(eventType)
                        .occurredAt(LocalDateTime.now())
                        .traceId(null)
                        .sequence(System.currentTimeMillis())
                        .data(data)
                        .build();

        sendEnvelopeToSession(
                session,
                envelope
        );
    }

    public void sendEnvelopeToSession(
            WebSocketSession session,
            Object envelope) {

        if (session == null || !session.isOpen()) {
            return;
        }

        try {
            String payload =
                    objectMapper.writeValueAsString(envelope);

            /*
             * WebSocketSession 不是严格线程安全的。
             * 同一个 session 多线程 send 时需要串行化。
             */
            synchronized (session) {
                if (session.isOpen()) {
                    session.sendMessage(
                            new TextMessage(payload)
                    );
                }
            }

        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "WebSocket 消息序列化失败"
            );

        } catch (IOException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_WS_SEND_FAILED,
                    "WebSocket 消息发送失败"
            );
        }
    }

    public void sendToUser(
            String userType,
            Long userId,
            String eventType,
            Object data) {

        Set<String> sessionIds =
                userSessionMap.get(
                        userKey(userType, userId)
                );

        if (sessionIds == null || sessionIds.isEmpty()) {
            return;
        }

        sessionIds.forEach(sessionId -> {
            WebSocketSession session =
                    sessionMap.get(sessionId);

            if (session != null && session.isOpen()) {
                sendToSession(
                        session,
                        eventType,
                        data
                );
            }
        });
    }

    public void sendToOrderSubscribers(
            Long orderId,
            String eventType,
            Object data) {

        Set<String> sessionIds =
                orderSubscribeMap.get(orderId);

        if (sessionIds == null || sessionIds.isEmpty()) {
            return;
        }

        sessionIds.forEach(sessionId -> {
            WebSocketSession session =
                    sessionMap.get(sessionId);

            if (session != null && session.isOpen()) {
                sendToSession(
                        session,
                        eventType,
                        data
                );
            }
        });
    }

    public boolean isOnline(
            String userType,
            Long userId) {

        Set<String> sessions =
                userSessionMap.get(
                        userKey(userType, userId)
                );

        return sessions != null && !sessions.isEmpty();
    }

    public RealtimeWsPrincipal getPrincipal(
            WebSocketSession session) {

        Object value =
                session.getAttributes()
                        .get(
                                RealtimeWsPrincipal
                                        .SESSION_ATTRIBUTE_KEY
                        );

        if (!(value instanceof RealtimeWsPrincipal principal)) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "WebSocket 未认证"
            );
        }

        return principal;
    }

    private RealtimeWsPrincipal getPrincipalQuietly(
            WebSocketSession session) {

        Object value =
                session.getAttributes()
                        .get(
                                RealtimeWsPrincipal
                                        .SESSION_ATTRIBUTE_KEY
                        );

        if (value instanceof RealtimeWsPrincipal principal) {
            return principal;
        }

        return null;
    }

    private String userKey(
            RealtimeWsPrincipal principal) {

        return userKey(
                principal.getUserType(),
                principal.getUserId()
        );
    }

    private String userKey(
            String userType,
            Long userId) {

        return userType + ":" + userId;
    }

    @Getter
    public static class OnlineSnapshot {

        private final Integer sessionCount;

        private final Integer userCount;

        public OnlineSnapshot(
                Integer sessionCount,
                Integer userCount) {

            this.sessionCount = sessionCount;
            this.userCount = userCount;
        }
    }

    public OnlineSnapshot snapshot() {
        return new OnlineSnapshot(
                sessionMap.size(),
                userSessionMap.size()
        );
    }
}