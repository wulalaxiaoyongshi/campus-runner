package com.campus.runner.modules.realtime.controller;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.realtime.dto.ChatMessageCursorQueryDTO;
import com.campus.runner.modules.realtime.dto.ChatMessageRecallRequest;
import com.campus.runner.modules.realtime.dto.ChatMessageSendRequest;
import com.campus.runner.modules.realtime.dto.ConversationPageQueryDTO;
import com.campus.runner.modules.realtime.dto.ConversationReadRequest;
import com.campus.runner.modules.realtime.dto.CreateOrderConversationRequest;
import com.campus.runner.modules.realtime.service.AppRealtimeConversationService;
import com.campus.runner.modules.realtime.vo.ChatMessageCursorPageVO;
import com.campus.runner.modules.realtime.vo.ChatMessageVO;
import com.campus.runner.modules.realtime.vo.RealtimeConversationDetailVO;
import com.campus.runner.modules.realtime.vo.RealtimeConversationPageVO;
import com.campus.runner.modules.realtime.vo.RealtimeOperationResultVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * App 端实时会话接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1")
public class AppRealtimeConversationController {

    private final AppRealtimeConversationService
            appRealtimeConversationService;

    /**
     * 创建或获取订单会话。
     *
     * POST /app-api/v1/orders/{orderId}/conversation
     */
    @PostMapping("/orders/{orderId}/conversation")
    public Result<RealtimeConversationDetailVO>
    createOrGetOrderConversation(
            @PathVariable Long orderId,
            @RequestBody(required = false)
            CreateOrderConversationRequest request) {

        return Result.success(
                appRealtimeConversationService
                        .createOrGetOrderConversation(
                                orderId,
                                request
                        )
        );
    }

    /**
     * 查询我的会话列表。
     *
     * GET /app-api/v1/conversations
     */
    @GetMapping("/conversations")
    public Result<PageResult<RealtimeConversationPageVO>>
    pageMyConversations(
            ConversationPageQueryDTO queryDTO) {

        return Result.success(
                appRealtimeConversationService
                        .pageMyConversations(queryDTO)
        );
    }

    /**
     * 查询我的会话详情。
     *
     * GET /app-api/v1/conversations/{conversationId}
     */
    @GetMapping("/conversations/{conversationId}")
    public Result<RealtimeConversationDetailVO>
    getMyConversationDetail(
            @PathVariable Long conversationId) {

        return Result.success(
                appRealtimeConversationService
                        .getMyConversationDetail(
                                conversationId
                        )
        );
    }

    /**
     * 查询会话历史消息。
     *
     * GET /app-api/v1/conversations/{conversationId}/messages
     */
    @GetMapping("/conversations/{conversationId}/messages")
    public Result<ChatMessageCursorPageVO> pageMessages(
            @PathVariable Long conversationId,
            ChatMessageCursorQueryDTO queryDTO) {

        return Result.success(
                appRealtimeConversationService
                        .pageMessages(
                                conversationId,
                                queryDTO
                        )
        );
    }

    /**
     * 发送消息。
     *
     * POST /app-api/v1/conversations/{conversationId}/messages
     */
    @PostMapping("/conversations/{conversationId}/messages")
    public Result<ChatMessageVO> sendMessage(
            @PathVariable Long conversationId,
            @Valid @RequestBody
            ChatMessageSendRequest request) {

        return Result.success(
                appRealtimeConversationService
                        .sendMessage(
                                conversationId,
                                request
                        )
        );
    }

    /**
     * 撤回消息。
     *
     * POST /app-api/v1/conversations/{conversationId}/messages/{messageId}/recall
     */
    @PostMapping("/conversations/{conversationId}/messages/{messageId}/recall")
    public Result<RealtimeOperationResultVO> recallMessage(
            @PathVariable Long conversationId,
            @PathVariable Long messageId,
            @Valid @RequestBody
            ChatMessageRecallRequest request) {

        return Result.success(
                appRealtimeConversationService
                        .recallMessage(
                                conversationId,
                                messageId,
                                request
                        )
        );
    }

    /**
     * 会话已读。
     *
     * POST /app-api/v1/conversations/{conversationId}/read
     */
    @PostMapping("/conversations/{conversationId}/read")
    public Result<RealtimeOperationResultVO> markRead(
            @PathVariable Long conversationId,
            @Valid @RequestBody
            ConversationReadRequest request) {

        return Result.success(
                appRealtimeConversationService
                        .markRead(
                                conversationId,
                                request
                        )
        );
    }
}