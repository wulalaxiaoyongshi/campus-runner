package com.campus.runner.modules.ai.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.ai.dto.AiComplaintAnalysisFeedbackRequest;
import com.campus.runner.modules.ai.dto.AiRequestIdBody;
import com.campus.runner.modules.ai.service.AdminAiComplaintAnalysisService;
import com.campus.runner.modules.ai.support.AiIdempotencyKeyValidator;
import com.campus.runner.modules.ai.vo.AiComplaintAnalysisVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 后台投诉 AI 辅助分析接口。
 *
 * 注意：
 * AI 只能输出辅助分析和处理建议，
 * 不能直接修改投诉状态、退款金额、处罚金额或用户信用分。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1")
public class AdminAiComplaintAnalysisController {

    private final AdminAiComplaintAnalysisService service;

    private final AiIdempotencyKeyValidator idempotencyKeyValidator;

    /**
     * 首次生成投诉 AI 分析。
     */
    @PostMapping("/complaints/{complaintId}/ai-analysis")
    public Result<AiComplaintAnalysisVO> generate(
            @PathVariable
            @Positive
            Long complaintId,

            @RequestHeader(
                    value = "Idempotency-Key",
                    required = false
            )
            String idempotencyKey,

            @Valid
            @RequestBody
            AiRequestIdBody request) {

        authorize();

        request.setRequestId(idempotencyKeyValidator.validateAndResolve(idempotencyKey, request.getRequestId()));

        return Result.success(service.generate(complaintId, request));
    }

    /**
     * 查询最新一次成功的投诉 AI 分析。
     */
    @GetMapping("/complaints/{complaintId}/ai-analysis")
    public Result<AiComplaintAnalysisVO> getLatest(
            @PathVariable
            @Positive
            Long complaintId) {

        authorize();

        return Result.success(
                service.getLatest(
                        complaintId
                )
        );
    }

    /**
     * 使用当前最新投诉事实重新生成分析。
     */
    @PostMapping("/complaints/{complaintId}/ai-analysis/regenerate")
    public Result<AiComplaintAnalysisVO> regenerate(
            @PathVariable
            @Positive
            Long complaintId,

            @RequestHeader(
                    value = "Idempotency-Key",
                    required = false
            )
            String idempotencyKey,

            @Valid
            @RequestBody
            AiRequestIdBody request) {

        authorize();

        request.setRequestId(
                idempotencyKeyValidator.validateAndResolve(
                        idempotencyKey,
                        request.getRequestId()
                )
        );

        return Result.success(
                service.regenerate(
                        complaintId,
                        request
                )
        );
    }

    /**
     * 管理员反馈 AI 分析质量。
     */
    @PostMapping("/ai/complaint-analyses/{analysisId}/feedback")
    public Result<Boolean> feedback(
            @PathVariable
            @Positive
            Long analysisId,

            @Valid
            @RequestBody
            AiComplaintAnalysisFeedbackRequest request) {

        authorize();

        return Result.success(
                service.feedback(
                        analysisId,
                        request
                )
        );
    }

    private void authorize() {
        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.COMPLAINT_AI_ANALYSIS
        );
    }
}