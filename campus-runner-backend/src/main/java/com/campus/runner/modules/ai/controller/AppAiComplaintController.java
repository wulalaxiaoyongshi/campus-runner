package com.campus.runner.modules.ai.controller;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.ai.dto.AiComplaintDraftAnalyzeRequest;
import com.campus.runner.modules.ai.service.AppAiComplaintService;
import com.campus.runner.modules.ai.support.AiIdempotencyKeyValidator;
import com.campus.runner.modules.ai.vo.AiComplaintAnalysisVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序投诉草稿 AI 分析接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1")
public class AppAiComplaintController {

    private final AppAiComplaintService service;

    private final AiIdempotencyKeyValidator idempotencyKeyValidator;

    /**
     * 智能整理投诉草稿。
     */
    @PostMapping("/ai/complaint-drafts/analyze")
    public Result<AiComplaintAnalysisVO> analyzeDraft(
            @RequestHeader(
                    value = "Idempotency-Key",
                    required = false
            )
            String idempotencyKey,

            @Valid
            @RequestBody
            AiComplaintDraftAnalyzeRequest request) {

        StpKit.APP.checkLogin();

        request.setRequestId(
                idempotencyKeyValidator.validateAndResolve(
                        idempotencyKey,
                        request.getRequestId()
                )
        );

        return Result.success(
                service.analyzeDraft(
                        request
                )
        );
    }
}