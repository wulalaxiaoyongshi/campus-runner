package com.campus.runner.modules.realtime.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.realtime.dto.ChatMessageCursorQueryDTO;
import com.campus.runner.modules.realtime.dto.ChatMessageRecallRequest;
import com.campus.runner.modules.realtime.dto.ChatMessageSendRequest;
import com.campus.runner.modules.realtime.dto.ConversationPageQueryDTO;
import com.campus.runner.modules.realtime.dto.ConversationReadRequest;
import com.campus.runner.modules.realtime.dto.CreateOrderConversationRequest;
import com.campus.runner.modules.realtime.vo.ChatMessageCursorPageVO;
import com.campus.runner.modules.realtime.vo.ChatMessageVO;
import com.campus.runner.modules.realtime.vo.RealtimeConversationDetailVO;
import com.campus.runner.modules.realtime.vo.RealtimeConversationPageVO;
import com.campus.runner.modules.realtime.vo.RealtimeOperationResultVO;

/**
 * App 端实时会话服务。
 */
public interface AppRealtimeConversationService {

    /**
     * 创建或获取订单会话。
     */
    RealtimeConversationDetailVO createOrGetOrderConversation(
            Long orderId,
            CreateOrderConversationRequest request
    );

    /**
     * 分页查询我的会话。
     */
    PageResult<RealtimeConversationPageVO> pageMyConversations(
            ConversationPageQueryDTO queryDTO
    );

    /**
     * 查询我的会话详情。
     */
    RealtimeConversationDetailVO getMyConversationDetail(
            Long conversationId
    );

    /**
     * 查询会话历史消息。
     */
    ChatMessageCursorPageVO pageMessages(
            Long conversationId,
            ChatMessageCursorQueryDTO queryDTO
    );

    /**
     * REST 发送消息。
     */
    ChatMessageVO sendMessage(
            Long conversationId,
            ChatMessageSendRequest request
    );

    /**
     * WebSocket 发送消息。
     */
    ChatMessageVO sendMessageByUserId(
            Long currentUserId,
            Long conversationId,
            ChatMessageSendRequest request
    );

    /**
     * 撤回消息。
     */
    RealtimeOperationResultVO recallMessage(
            Long conversationId,
            Long messageId,
            ChatMessageRecallRequest request
    );

    /**
     * 会话已读。
     */
    RealtimeOperationResultVO markRead(
            Long conversationId,
            ConversationReadRequest request
    );

    /**
     * WebSocket 会话已读。
     */
    RealtimeOperationResultVO markReadByUserId(
            Long currentUserId,
            Long conversationId,
            ConversationReadRequest request
    );
}