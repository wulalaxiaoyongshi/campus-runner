package com.campus.runner.modules.ai.controller;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.ai.dto.AiCustomerChatRequest;
import com.campus.runner.modules.ai.dto.AiCustomerMessageCursorQueryDTO;
import com.campus.runner.modules.ai.dto.AiCustomerSessionCreateRequest;
import com.campus.runner.modules.ai.dto.AiCustomerSessionPageQueryDTO;
import com.campus.runner.modules.ai.dto.AiHandoffRequest;
import com.campus.runner.modules.ai.dto.AiMessageFeedbackRequest;
import com.campus.runner.modules.ai.service.AppAiCustomerService;
import com.campus.runner.modules.ai.vo.AiCustomerChatResponseVO;
import com.campus.runner.modules.ai.vo.AiCustomerMessageCursorPageVO;
import com.campus.runner.modules.ai.vo.AiCustomerSessionVO;
import com.campus.runner.modules.ai.vo.HumanServiceConversationVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/ai/customer-service")
public class AppAiCustomerServiceController {

    private final AppAiCustomerService appAiCustomerService;

    @PostMapping("/sessions")
    public Result<AiCustomerSessionVO> createSession(
            @Valid @RequestBody AiCustomerSessionCreateRequest request) {
        StpKit.APP.checkLogin();
        return Result.success(appAiCustomerService.createSession(request));
    }

    @GetMapping("/sessions")
    public Result<PageResult<AiCustomerSessionVO>> pageMySessions(
            @Valid AiCustomerSessionPageQueryDTO query) {
        StpKit.APP.checkLogin();
        return Result.success(appAiCustomerService.pageMySessions(query));
    }

    @GetMapping("/sessions/{sessionId}")
    public Result<AiCustomerSessionVO> getMySessionDetail(
            @PathVariable @Positive Long sessionId) {
        StpKit.APP.checkLogin();
        return Result.success(appAiCustomerService.getMySessionDetail(sessionId));
    }

    @DeleteMapping("/sessions/{sessionId}")
    public Result<Void> closeMySession(
            @PathVariable @Positive Long sessionId) {
        StpKit.APP.checkLogin();
        appAiCustomerService.closeMySession(sessionId);
        return Result.success();
    }

    @PostMapping("/sessions/{sessionId}/chat")
    public Result<AiCustomerChatResponseVO> chat(
            @PathVariable @Positive Long sessionId,
            @Valid @RequestBody AiCustomerChatRequest request) {
        StpKit.APP.checkLogin();
        return Result.success(appAiCustomerService.chat(sessionId, request));
    }

    @PostMapping(value = "/sessions/{sessionId}/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(
            @PathVariable @Positive Long sessionId,
            @Valid @RequestBody AiCustomerChatRequest request) {
        StpKit.APP.checkLogin();
        return appAiCustomerService.streamChat(sessionId, request);
    }

    @GetMapping("/sessions/{sessionId}/messages")
    public Result<AiCustomerMessageCursorPageVO> pageMessages(
            @PathVariable @Positive Long sessionId,
            @Valid AiCustomerMessageCursorQueryDTO query) {
        StpKit.APP.checkLogin();
        return Result.success(appAiCustomerService.pageMessages(sessionId, query));
    }

    @PostMapping("/sessions/{sessionId}/handoff")
    public Result<HumanServiceConversationVO> requestHandoff(
            @PathVariable @Positive Long sessionId,
            @Valid @RequestBody AiHandoffRequest request) {
        StpKit.APP.checkLogin();
        return Result.success(appAiCustomerService.requestHandoff(sessionId, request));
    }

    @PostMapping("/messages/{messageId}/feedback")
    public Result<Void> feedback(
            @PathVariable @Positive Long messageId,
            @Valid @RequestBody AiMessageFeedbackRequest request) {
        StpKit.APP.checkLogin();
        appAiCustomerService.feedback(messageId, request);
        return Result.success();
    }
}
