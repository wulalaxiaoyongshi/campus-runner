package com.campus.runner.modules.realtime.websocket;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.realtime.dto.ChatMessageSendRequest;
import com.campus.runner.modules.realtime.dto.ConversationReadRequest;
import com.campus.runner.modules.realtime.dto.RunnerLocationReportRequest;
import com.campus.runner.modules.realtime.dto.WsEnvelope;
import com.campus.runner.modules.realtime.enums.RealtimeLocationSourceTypeEnum;
import com.campus.runner.modules.realtime.enums.RealtimeWsEventTypeConstant;
import com.campus.runner.modules.realtime.service.AppRealtimeConversationService;
import com.campus.runner.modules.realtime.service.AppRealtimeLocationService;
import com.campus.runner.modules.realtime.support.RealtimeWsPrincipal;
import com.campus.runner.modules.realtime.vo.ChatMessageVO;
import com.campus.runner.modules.realtime.vo.RealtimeOperationResultVO;
import com.campus.runner.modules.realtime.vo.RunnerLocationVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * WebSocket 消息路由器。
 *
 * 第五批已接入：
 * 1. PING
 * 2. SUBSCRIBE.ORDER
 * 3. CHAT.SEND
 * 4. CHAT.READ
 * 5. RUNNER.LOCATION.UPDATE
 */
@Component
@RequiredArgsConstructor
public class RealtimeWsMessageRouter {

    private final RealtimeSessionManager
            realtimeSessionManager;

    private final AppRealtimeConversationService
            appRealtimeConversationService;

    private final AppRealtimeLocationService
            appRealtimeLocationService;

    private final ObjectMapper objectMapper;

    public void route(
            WebSocketSession session,
            RealtimeWsPrincipal principal,
            WsEnvelope<JsonNode> envelope) {

        if (envelope == null
                || envelope.getEventType() == null) {

            sendError(
                    session,
                    ErrorCodeEnum.PARAM_ERROR.getCode(),
                    "事件类型不能为空"
            );
            return;
        }

        String eventType =
                envelope.getEventType();

        try {
            switch (eventType) {
                case RealtimeWsEventTypeConstant.PING ->
                        handlePing(session, envelope);

                case RealtimeWsEventTypeConstant.SUBSCRIBE_ORDER ->
                        handleSubscribeOrder(
                                session,
                                envelope
                        );

                case RealtimeWsEventTypeConstant.CHAT_SEND ->
                        handleChatSend(
                                session,
                                principal,
                                envelope
                        );

                case RealtimeWsEventTypeConstant.CHAT_READ ->
                        handleChatRead(
                                session,
                                principal,
                                envelope
                        );

                case RealtimeWsEventTypeConstant.RUNNER_LOCATION_UPDATE ->
                        handleRunnerLocationUpdate(
                                session,
                                principal,
                                envelope
                        );

                case RealtimeWsEventTypeConstant.PRESENCE_UPDATE ->
                        sendError(
                                session,
                                ErrorCodeEnum.PARAM_ERROR.getCode(),
                                "PRESENCE.UPDATE 将在后续批次接入"
                        );

                default ->
                        sendError(
                                session,
                                ErrorCodeEnum.PARAM_ERROR.getCode(),
                                "不支持的事件类型：" + eventType
                        );
            }

        } catch (BusinessException exception) {
            sendError(
                    session,
                    exception.getCode(),
                    exception.getMessage()
            );

        } catch (Exception exception) {
            sendError(
                    session,
                    ErrorCodeEnum.SYSTEM_ERROR.getCode(),
                    "WebSocket事件处理失败"
            );
        }
    }

    private void handlePing(
            WebSocketSession session,
            WsEnvelope<JsonNode> request) {

        WsEnvelope<Map<String, Object>> response =
                WsEnvelope.<Map<String, Object>>builder()
                        .eventId(UUID.randomUUID().toString())
                        .eventType(
                                RealtimeWsEventTypeConstant.PONG
                        )
                        .occurredAt(LocalDateTime.now())
                        .traceId(request.getTraceId())
                        .sequence(System.currentTimeMillis())
                        .data(Map.of(
                                "serverTime",
                                LocalDateTime.now().toString()
                        ))
                        .build();

        realtimeSessionManager.sendEnvelopeToSession(
                session,
                response
        );
    }

    private void handleSubscribeOrder(
            WebSocketSession session,
            WsEnvelope<JsonNode> request) {

        JsonNode data =
                request.getData();

        if (data == null
                || data.get("orderId") == null
                || !data.get("orderId").canConvertToLong()) {

            sendError(
                    session,
                    ErrorCodeEnum.PARAM_ERROR.getCode(),
                    "订阅订单ID不能为空"
            );
            return;
        }

        Long orderId =
                data.get("orderId").asLong();

        realtimeSessionManager.subscribeOrder(
                session,
                orderId
        );

        realtimeSessionManager.sendToSession(
                session,
                RealtimeWsEventTypeConstant.WS_CONNECTED,
                Map.of(
                        "subscribedOrderId",
                        orderId,
                        "message",
                        "订单订阅成功"
                )
        );
    }

    private void handleChatSend(
            WebSocketSession session,
            RealtimeWsPrincipal principal,
            WsEnvelope<JsonNode> request) {

        JsonNode data =
                request.getData();

        if (data == null
                || data.get("conversationId") == null
                || !data.get("conversationId").canConvertToLong()) {

            sendError(
                    session,
                    ErrorCodeEnum.PARAM_ERROR.getCode(),
                    "conversationId不能为空"
            );
            return;
        }

        Long conversationId =
                data.get("conversationId").asLong();

        ChatMessageSendRequest sendRequest =
                objectMapper.convertValue(
                        data,
                        ChatMessageSendRequest.class
                );

        ChatMessageVO messageVO =
                appRealtimeConversationService
                        .sendMessageByUserId(
                                principal.getUserId(),
                                conversationId,
                                sendRequest
                        );

        realtimeSessionManager.sendToSession(
                session,
                RealtimeWsEventTypeConstant.CHAT_MESSAGE_CREATED,
                messageVO
        );
    }

    private void handleChatRead(
            WebSocketSession session,
            RealtimeWsPrincipal principal,
            WsEnvelope<JsonNode> request) {

        JsonNode data =
                request.getData();

        if (data == null
                || data.get("conversationId") == null
                || !data.get("conversationId").canConvertToLong()) {

            sendError(
                    session,
                    ErrorCodeEnum.PARAM_ERROR.getCode(),
                    "conversationId不能为空"
            );
            return;
        }

        Long conversationId =
                data.get("conversationId").asLong();

        ConversationReadRequest readRequest =
                objectMapper.convertValue(
                        data,
                        ConversationReadRequest.class
                );

        RealtimeOperationResultVO result =
                appRealtimeConversationService
                        .markReadByUserId(
                                principal.getUserId(),
                                conversationId,
                                readRequest
                        );

        realtimeSessionManager.sendToSession(
                session,
                RealtimeWsEventTypeConstant.CHAT_MESSAGE_STATUS,
                result
        );
    }

    private void handleRunnerLocationUpdate(
            WebSocketSession session,
            RealtimeWsPrincipal principal,
            WsEnvelope<JsonNode> request) {

        JsonNode data =
                request.getData();

        if (data == null) {
            sendError(
                    session,
                    ErrorCodeEnum.PARAM_ERROR.getCode(),
                    "位置上报数据不能为空"
            );
            return;
        }

        RunnerLocationReportRequest reportRequest =
                objectMapper.convertValue(
                        data,
                        RunnerLocationReportRequest.class
                );

        reportRequest.setSourceType(
                RealtimeLocationSourceTypeEnum.WEBSOCKET.getCode()
        );

        RunnerLocationVO locationVO =
                appRealtimeLocationService
                        .reportRunnerLocationByUserId(
                                principal.getUserId(),
                                reportRequest
                        );

        realtimeSessionManager.sendToSession(
                session,
                RealtimeWsEventTypeConstant.RUNNER_LOCATION_CHANGED,
                locationVO
        );
    }

    private void sendError(
            WebSocketSession session,
            Integer code,
            String message) {

        realtimeSessionManager.sendToSession(
                session,
                RealtimeWsEventTypeConstant.WS_ERROR,
                Map.of(
                        "code",
                        code,
                        "message",
                        message
                )
        );
    }
}