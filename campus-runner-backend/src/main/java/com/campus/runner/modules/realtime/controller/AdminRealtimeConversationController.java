package com.campus.runner.modules.realtime.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.realtime.dto.AdminConversationPageQueryDTO;
import com.campus.runner.modules.realtime.dto.ChatMessageCursorQueryDTO;
import com.campus.runner.modules.realtime.dto.RealtimeModerationRequest;
import com.campus.runner.modules.realtime.service.AdminRealtimeConversationService;
import com.campus.runner.modules.realtime.vo.ChatMessageCursorPageVO;
import com.campus.runner.modules.realtime.vo.RealtimeConversationDetailVO;
import com.campus.runner.modules.realtime.vo.RealtimeConversationPageVO;
import com.campus.runner.modules.realtime.vo.RealtimeOperationResultVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * Admin 后台实时会话监管接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/realtime/conversations")
public class AdminRealtimeConversationController {

    private final AdminRealtimeConversationService
            adminRealtimeConversationService;

    /**
     * 后台分页查询实时会话。
     *
     * GET /admin-api/v1/realtime/conversations
     */
    @GetMapping
    public Result<PageResult<RealtimeConversationPageVO>>
    pageConversations(AdminConversationPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .REALTIME_CONVERSATION_QUERY
        );

        return Result.success(
                adminRealtimeConversationService
                        .pageConversations(queryDTO)
        );
    }

    /**
     * 后台查询实时会话详情。
     *
     * GET /admin-api/v1/realtime/conversations/{conversationId}
     */
    @GetMapping("/{conversationId}")
    public Result<RealtimeConversationDetailVO>
    getConversationDetail(@PathVariable Long conversationId) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .REALTIME_CONVERSATION_QUERY
        );

        return Result.success(
                adminRealtimeConversationService
                        .getConversationDetail(conversationId)
        );
    }

    /**
     * 后台查询实时会话消息。
     *
     * GET /admin-api/v1/realtime/conversations/{conversationId}/messages
     */
    @GetMapping("/{conversationId}/messages")
    public Result<ChatMessageCursorPageVO> pageMessages(
            @PathVariable Long conversationId,
            ChatMessageCursorQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .REALTIME_CONVERSATION_QUERY
        );

        return Result.success(
                adminRealtimeConversationService
                        .pageMessages(
                                conversationId,
                                queryDTO
                        )
        );
    }

    /**
     * 后台处置实时会话或消息。
     *
     * POST /admin-api/v1/realtime/conversations/{conversationId}/moderation
     */
    @PostMapping("/{conversationId}/moderation")
    public Result<RealtimeOperationResultVO> moderateConversation(
            @PathVariable Long conversationId,
            @Valid @RequestBody
            RealtimeModerationRequest request) {

        /*
         * HIDE_MESSAGE / RESTORE_MESSAGE 本质是消息审计；
         * MUTE / UNMUTE / CLOSE / WARN 本质是会话处置。
         *
         * 第一版统一要求 conversation:moderate。
         * 后面如果你要更细，可以根据 moderationType 再追加 message:audit。
         */
        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .REALTIME_CONVERSATION_MODERATE
        );

        return Result.success(
                adminRealtimeConversationService
                        .moderateConversation(
                                conversationId,
                                request
                        )
        );
    }
}