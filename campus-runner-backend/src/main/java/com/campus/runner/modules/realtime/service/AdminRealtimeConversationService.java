package com.campus.runner.modules.realtime.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.realtime.dto.AdminConversationPageQueryDTO;
import com.campus.runner.modules.realtime.dto.ChatMessageCursorQueryDTO;
import com.campus.runner.modules.realtime.dto.RealtimeModerationRequest;
import com.campus.runner.modules.realtime.vo.ChatMessageCursorPageVO;
import com.campus.runner.modules.realtime.vo.RealtimeConversationDetailVO;
import com.campus.runner.modules.realtime.vo.RealtimeConversationPageVO;
import com.campus.runner.modules.realtime.vo.RealtimeOperationResultVO;

/**
 * Admin 后台实时会话监管服务。
 */
public interface AdminRealtimeConversationService {

    /**
     * 后台分页查询实时会话。
     */
    PageResult<RealtimeConversationPageVO> pageConversations(
            AdminConversationPageQueryDTO queryDTO
    );

    /**
     * 后台查询实时会话详情。
     */
    RealtimeConversationDetailVO getConversationDetail(
            Long conversationId
    );

    /**
     * 后台查询会话消息。
     */
    ChatMessageCursorPageVO pageMessages(
            Long conversationId,
            ChatMessageCursorQueryDTO queryDTO
    );

    /**
     * 后台处置会话或消息。
     */
    RealtimeOperationResultVO moderateConversation(
            Long conversationId,
            RealtimeModerationRequest request
    );
}