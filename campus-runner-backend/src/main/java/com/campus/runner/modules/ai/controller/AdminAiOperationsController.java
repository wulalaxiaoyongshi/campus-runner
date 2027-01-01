package com.campus.runner.modules.ai.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.ai.dto.OpsAiExportRequest;
import com.campus.runner.modules.ai.dto.OpsAiQueryFeedbackRequest;
import com.campus.runner.modules.ai.dto.OpsAiQueryHistoryPageQueryDTO;
import com.campus.runner.modules.ai.dto.OpsAiQueryRequest;
import com.campus.runner.modules.ai.dto.OpsAiSessionCreateRequest;
import com.campus.runner.modules.ai.dto.OpsAiSessionPageQueryDTO;
import com.campus.runner.modules.ai.service.AdminAiOperationsService;
import com.campus.runner.modules.ai.vo.AsyncJobSummaryVO;
import com.campus.runner.modules.ai.vo.MetricDefinitionVO;
import com.campus.runner.modules.ai.vo.OpsAiQueryHistoryVO;
import com.campus.runner.modules.ai.vo.OpsAiQueryResultVO;
import com.campus.runner.modules.ai.vo.OpsAiSessionVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/ai/operations")
public class AdminAiOperationsController {

    private final AdminAiOperationsService adminAiOperationsService;

    @GetMapping("/metric-catalog")
    public Result<List<MetricDefinitionVO>> listMetricCatalog() {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_OPERATIONS_QUERY);
        return Result.success(adminAiOperationsService.listMetricCatalog());
    }

    @PostMapping("/sessions")
    public Result<OpsAiSessionVO> createSession(
            @Valid @RequestBody OpsAiSessionCreateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_OPERATIONS_QUERY);
        return Result.success(adminAiOperationsService.createSession(request));
    }

    @GetMapping("/sessions")
    public Result<PageResult<OpsAiSessionVO>> pageSessions(
            @Valid OpsAiSessionPageQueryDTO query) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_OPERATIONS_QUERY);
        return Result.success(adminAiOperationsService.pageSessions(query));
    }

    @GetMapping("/sessions/{sessionId}")
    public Result<OpsAiSessionVO> getSession(
            @PathVariable @Positive Long sessionId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_OPERATIONS_QUERY);
        return Result.success(adminAiOperationsService.getSession(sessionId));
    }

    @PostMapping("/sessions/{sessionId}/query")
    public Result<OpsAiQueryResultVO> query(
            @PathVariable @Positive Long sessionId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody OpsAiQueryRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_OPERATIONS_EXECUTE);
        return Result.success(adminAiOperationsService.query(sessionId, idempotencyKey, request));
    }

    @PostMapping(
            value = "/sessions/{sessionId}/query/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public SseEmitter streamQuery(
            @PathVariable @Positive Long sessionId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody OpsAiQueryRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_OPERATIONS_EXECUTE);
        return adminAiOperationsService.streamQuery(sessionId, idempotencyKey, request);
    }

    @GetMapping("/query-history")
    public Result<PageResult<OpsAiQueryHistoryVO>> pageQueryHistory(
            @Valid OpsAiQueryHistoryPageQueryDTO query) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_OPERATIONS_QUERY);
        return Result.success(adminAiOperationsService.pageQueryHistory(query));
    }

    @GetMapping("/queries/{queryId}")
    public Result<OpsAiQueryResultVO> getQueryResult(
            @PathVariable @Positive Long queryId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_OPERATIONS_QUERY);
        return Result.success(adminAiOperationsService.getQueryResult(queryId));
    }

    @PostMapping("/queries/{queryId}/exports")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Result<AsyncJobSummaryVO> exportQuery(
            @PathVariable @Positive Long queryId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody OpsAiExportRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_OPERATIONS_EXPORT);
        return Result.success(adminAiOperationsService.exportQuery(queryId, idempotencyKey, request));
    }

    @PostMapping("/queries/{queryId}/feedback")
    public Result<Boolean> feedback(
            @PathVariable @Positive Long queryId,
            @Valid @RequestBody OpsAiQueryFeedbackRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.AI_OPERATIONS_QUERY);
        return Result.success(adminAiOperationsService.feedback(queryId, request));
    }
}
