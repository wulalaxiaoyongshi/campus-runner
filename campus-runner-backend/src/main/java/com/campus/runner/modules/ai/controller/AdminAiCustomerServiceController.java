package com.campus.runner.modules.ai.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.ai.dto.HumanServiceCloseRequest;
import com.campus.runner.modules.ai.dto.HumanServiceConversationPageQueryDTO;
import com.campus.runner.modules.ai.dto.HumanServiceReplyRequest;
import com.campus.runner.modules.ai.dto.HumanServiceTakeoverRequest;
import com.campus.runner.modules.ai.dto.HumanServiceTransferRequest;
import com.campus.runner.modules.ai.dto.UnansweredQuestionPageQueryDTO;
import com.campus.runner.modules.ai.service.AdminAiCustomerService;
import com.campus.runner.modules.ai.vo.HumanServiceConversationVO;
import com.campus.runner.modules.ai.vo.UnansweredQuestionVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/ai")
public class AdminAiCustomerServiceController {

    private final AdminAiCustomerService adminAiCustomerService;

    @GetMapping("/customer-service/conversations")
    public Result<PageResult<HumanServiceConversationVO>> pageConversations(
            @Valid HumanServiceConversationPageQueryDTO query) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_CUSTOMER_SERVICE_QUERY);
        return Result.success(adminAiCustomerService.pageConversations(query));
    }

    @GetMapping("/customer-service/conversations/{conversationId}")
    public Result<HumanServiceConversationVO> getConversationDetail(
            @PathVariable @Positive Long conversationId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_CUSTOMER_SERVICE_QUERY);
        return Result.success(adminAiCustomerService.getConversationDetail(conversationId));
    }

    @PostMapping("/customer-service/conversations/{conversationId}/takeover")
    public Result<HumanServiceConversationVO> takeover(
            @PathVariable @Positive Long conversationId,
            @Valid @RequestBody HumanServiceTakeoverRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_CUSTOMER_SERVICE_HANDLE);
        return Result.success(adminAiCustomerService.takeover(conversationId, request));
    }

    @PostMapping("/customer-service/conversations/{conversationId}/reply")
    public Result<HumanServiceConversationVO> reply(
            @PathVariable @Positive Long conversationId,
            @Valid @RequestBody HumanServiceReplyRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_CUSTOMER_SERVICE_HANDLE);
        return Result.success(adminAiCustomerService.reply(conversationId, request));
    }

    @PostMapping("/customer-service/conversations/{conversationId}/transfer")
    public Result<HumanServiceConversationVO> transfer(
            @PathVariable @Positive Long conversationId,
            @Valid @RequestBody HumanServiceTransferRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_CUSTOMER_SERVICE_TRANSFER);
        return Result.success(adminAiCustomerService.transfer(conversationId, request));
    }

    @PostMapping("/customer-service/conversations/{conversationId}/close")
    public Result<HumanServiceConversationVO> close(
            @PathVariable @Positive Long conversationId,
            @Valid @RequestBody HumanServiceCloseRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_CUSTOMER_SERVICE_HANDLE);
        return Result.success(adminAiCustomerService.close(conversationId, request));
    }

    @GetMapping("/unanswered-questions")
    public Result<PageResult<UnansweredQuestionVO>> pageUnansweredQuestions(
            @Valid UnansweredQuestionPageQueryDTO query) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_CUSTOMER_SERVICE_ANALYSIS);
        return Result.success(adminAiCustomerService.pageUnansweredQuestions(query));
    }
}
