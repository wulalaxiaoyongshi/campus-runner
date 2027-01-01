package com.campus.runner.modules.ai.operations.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.ai.dto.OpsAiQueryHistoryPageQueryDTO;
import com.campus.runner.modules.ai.dto.OpsAiQueryRequest;
import com.campus.runner.modules.ai.entity.AiOpsQuery;
import com.campus.runner.modules.ai.entity.AiSession;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.enums.OpsAiQueryStatusEnum;
import com.campus.runner.modules.ai.mapper.AiOpsQueryMapper;
import com.campus.runner.modules.ai.operations.assembler.OpsAiQueryViewAssembler;
import com.campus.runner.modules.ai.operations.audit.OpsAiAuditService;
import com.campus.runner.modules.ai.operations.context.OpsAdminContext;
import com.campus.runner.modules.ai.operations.context.OpsAdminContextService;
import com.campus.runner.modules.ai.operations.model.OpsAiExecutionListener;
import com.campus.runner.modules.ai.operations.model.OpsAiQueryExecutionOutcome;
import com.campus.runner.modules.ai.operations.model.OpsAiQueryExecutionRequest;
import com.campus.runner.modules.ai.operations.orchestration.OpsAiQueryOrchestrator;
import com.campus.runner.modules.ai.operations.persistence.OpsAiQueryClaimCommand;
import com.campus.runner.modules.ai.operations.persistence.OpsAiQueryClaimResult;
import com.campus.runner.modules.ai.operations.persistence.OpsAiQueryPersistenceService;
import com.campus.runner.modules.ai.operations.scope.OpsMetricDataScopeResolver;
import com.campus.runner.modules.ai.operations.support.OpsAiHashService;
import com.campus.runner.modules.ai.operations.support.OpsAiQueryWindow;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestMetadata;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestMetadataFactory;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestValidator;
import com.campus.runner.modules.ai.operations.support.OpsAiTimeRangeResolver;
import com.campus.runner.modules.ai.support.OpsMetricDataScope;
import com.campus.runner.modules.ai.vo.OpsAiQueryHistoryVO;
import com.campus.runner.modules.ai.vo.OpsAiQueryResultVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OpsAiQueryApplicationService {

    private final OpsAdminContextService adminContextService;
    private final OpsAiSessionApplicationService sessionService;
    private final OpsMetricDataScopeResolver dataScopeResolver;
    private final OpsAiTimeRangeResolver timeRangeResolver;
    private final OpsAiRequestValidator requestValidator;
    private final OpsAiHashService hashService;
    private final OpsAiQueryPersistenceService persistenceService;
    private final OpsAiQueryOrchestrator orchestrator;
    private final AiOpsQueryMapper queryMapper;
    private final OpsAiQueryViewAssembler assembler;
    private final OpsAiAuditService auditService;
    private final OpsAiRequestMetadataFactory metadataFactory;

    public OpsAiQueryResultVO execute(
            Long sessionId,
            String idempotencyKey,
            OpsAiQueryRequest request) {
        OpsAdminContext admin = adminContextService.current();
        OpsAiRequestMetadata metadata = metadataFactory.capture();
        return executeWithContext(
                admin,
                metadata,
                sessionId,
                idempotencyKey,
                request,
                false,
                OpsAiExecutionListener.NOOP
        );
    }

    public OpsAiQueryResultVO executeWithContext(
            OpsAdminContext admin,
            OpsAiRequestMetadata metadata,
            Long sessionId,
            String idempotencyKey,
            OpsAiQueryRequest request,
            boolean streamMode,
            OpsAiExecutionListener listener) {
        requirePermission(admin);
        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "request不能为空"
            );
        }

        String canonicalRequestId =
                requestValidator.requireMatchingRequestId(
                        idempotencyKey,
                        request.getRequestId()
                );
        String question = requestValidator.normalizeQuestion(
                request.getQuestion()
        );
        AiSession session = sessionService.requireOwnedActiveSession(
                sessionId,
                admin
        );
        OpsAiQueryWindow window = timeRangeResolver.resolve(
                request.getTimeRange()
        );
        OpsMetricDataScope scope =
                dataScopeResolver.resolveUsingDefaults(
                        admin,
                        request.getSchoolId(),
                        request.getCampusId(),
                        session.getSchoolId(),
                        session.getCampusId()
                );

        String requestHash = hashService.sha256(hashPayload(
                admin,
                sessionId,
                canonicalRequestId,
                question,
                window,
                scope,
                request.getPreferredChartType(),
                streamMode
        ));
        OpsAiQueryClaimCommand command =
                OpsAiQueryClaimCommand.builder()
                        .sessionId(sessionId)
                        .adminId(admin.adminId())
                        .scope(scope)
                        .question(question)
                        .requestId(canonicalRequestId)
                        .idempotencyKey(canonicalRequestId)
                        .requestHash(requestHash)
                        .streamMode(streamMode ? 1 : 0)
                        .traceId(metadata.traceId())
                        .build();

        OpsAiQueryClaimResult claim = persistenceService.claim(
                command
        );
        if (claim.replay()) {
            OpsAiQueryResultVO replay = assembler.toResult(
                    claim.query()
            );
            auditService.recordSuccess(
                    admin,
                    scope.getSchoolId(),
                    scope.getCampusId(),
                    streamMode ? "流式查询幂等回放" : "运营AI查询幂等回放",
                    claim.query().getId(),
                    claim.query().getQueryNo(),
                    auditRequest(command, window),
                    Map.of(
                            "queryId", claim.query().getId(),
                            "replayed", true
                    ),
                    metadata
            );
            return replay;
        }

        long started = System.currentTimeMillis();
        try {
            OpsAiQueryExecutionOutcome outcome = orchestrator.execute(
                    OpsAiQueryExecutionRequest.builder()
                            .sessionId(sessionId)
                            .queryId(claim.query().getId())
                            .question(question)
                            .startTime(window.startTime())
                            .endTime(window.endTime())
                            .dataScope(scope)
                            .preferredChartType(
                                    request.getPreferredChartType()
                            )
                            .traceId(metadata.traceId())
                            .admin(admin)
                            .build(),
                    listener
            );

            AiOpsQuery saved = persistenceService.completeSuccess(
                    command,
                    claim.query().getId(),
                    claim.processingToken(),
                    outcome
            );
            OpsAiQueryResultVO result = assembler.toResult(saved);
            auditService.recordSuccess(
                    admin,
                    scope.getSchoolId(),
                    scope.getCampusId(),
                    streamMode ? "执行运营AI流式查询" : "执行运营AI查询",
                    saved.getId(),
                    saved.getQueryNo(),
                    auditRequest(command, window),
                    Map.of(
                            "queryId", saved.getId(),
                            "metricsUsed", outcome.metricResults()
                                    .stream()
                                    .map(item -> item.getMetricCode())
                                    .toList(),
                            "latencyMs", outcome.latencyMs()
                    ),
                    metadata
            );
            return result;
        } catch (BusinessException exception) {
            String status = OpsAiErrorCode.QUERY_BLOCKED.getCode()
                    .equals(exception.getCode())
                    ? OpsAiQueryStatusEnum.BLOCKED.getCode()
                    : OpsAiQueryStatusEnum.FAILED.getCode();
            persistenceService.completeFailure(
                    command,
                    claim.query().getId(),
                    claim.processingToken(),
                    status,
                    exception.getCode(),
                    exception.getMessage(),
                    System.currentTimeMillis() - started
            );
            auditService.recordFailure(
                    admin,
                    scope.getSchoolId(),
                    scope.getCampusId(),
                    streamMode ? "执行运营AI流式查询" : "执行运营AI查询",
                    claim.query().getId(),
                    claim.query().getQueryNo(),
                    auditRequest(command, window),
                    exception,
                    metadata
            );
            throw exception;
        } catch (RuntimeException exception) {
            persistenceService.completeFailure(
                    command,
                    claim.query().getId(),
                    claim.processingToken(),
                    OpsAiQueryStatusEnum.FAILED.getCode(),
                    ErrorCodeEnum.SYSTEM_ERROR.getCode(),
                    "运营AI查询执行失败",
                    System.currentTimeMillis() - started
            );
            auditService.recordFailure(
                    admin,
                    scope.getSchoolId(),
                    scope.getCampusId(),
                    streamMode ? "执行运营AI流式查询" : "执行运营AI查询",
                    claim.query().getId(),
                    claim.query().getQueryNo(),
                    auditRequest(command, window),
                    exception,
                    metadata
            );
            throw exception;
        }
    }

    public PageResult<OpsAiQueryHistoryVO> pageHistory(
            OpsAiQueryHistoryPageQueryDTO input) {
        OpsAdminContext admin = adminContextService.current();
        requireQueryPermission(admin);
        long pageNo = input == null || input.getPageNo() == null
                ? 1L
                : input.getPageNo();
        long pageSize = input == null || input.getPageSize() == null
                ? 10L
                : Math.min(input.getPageSize(), 100L);

        LambdaQueryWrapper<AiOpsQuery> wrapper =
                new LambdaQueryWrapper<AiOpsQuery>()
                        .eq(AiOpsQuery::getAdminId, admin.adminId())
                        .orderByDesc(AiOpsQuery::getCreateTime)
                        .orderByDesc(AiOpsQuery::getId);
        if (input != null && input.getSessionId() != null) {
            wrapper.eq(
                    AiOpsQuery::getSessionId,
                    input.getSessionId()
            );
        }
        if (input != null
                && StringUtils.hasText(input.getStatus())) {
            wrapper.eq(
                    AiOpsQuery::getStatus,
                    input.getStatus().trim().toUpperCase()
            );
        }

        IPage<AiOpsQuery> page = queryMapper.selectPage(
                new Page<>(pageNo, pageSize),
                wrapper
        );
        return PageResult.of(
                page.getRecords()
                        .stream()
                        .map(assembler::toHistory)
                        .toList(),
                page.getTotal(),
                pageNo,
                pageSize
        );
    }

    public OpsAiQueryResultVO getResult(Long queryId) {
        OpsAdminContext admin = adminContextService.current();
        requireQueryPermission(admin);
        AiOpsQuery query = loadVisibleQuery(queryId, admin);
        return assembler.toResult(query);
    }

    public AiOpsQuery loadVisibleQuery(
            Long queryId,
            OpsAdminContext admin) {
        if (queryId == null || queryId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "queryId不合法"
            );
        }
        AiOpsQuery query = queryMapper.selectById(queryId);
        if (query == null) {
            throw new BusinessException(
                    OpsAiErrorCode.QUERY_NOT_FOUND
            );
        }
        if (!admin.superAdmin()
                && !admin.adminId().equals(query.getAdminId())) {
            throw new BusinessException(
                    OpsAiErrorCode.DATA_SCOPE_FORBIDDEN
            );
        }
        return query;
    }

    private Map<String, Object> hashPayload(
            OpsAdminContext admin,
            Long sessionId,
            String requestId,
            String question,
            OpsAiQueryWindow window,
            OpsMetricDataScope scope,
            String chartType,
            boolean streamMode) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", "OPS_AI_QUERY");
        payload.put("adminId", admin.adminId());
        payload.put("sessionId", sessionId);
        payload.put("requestId", requestId);
        payload.put("question", question);
        payload.put("startTime", window.startTime());
        payload.put("endTime", window.endTime());
        payload.put("schoolId", scope.getSchoolId());
        payload.put("campusId", scope.getCampusId());
        payload.put("chartType", chartType);
        payload.put("streamMode", streamMode);
        return payload;
    }

    private Map<String, Object> auditRequest(
            OpsAiQueryClaimCommand command,
            OpsAiQueryWindow window) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("requestId", command.requestId());
        values.put("sessionId", command.sessionId());
        values.put("questionPreview", preview(command.question()));
        values.put("startTime", window.startTime());
        values.put("endTime", window.endTime());
        values.put("schoolId", command.scope().getSchoolId());
        values.put("campusId", command.scope().getCampusId());
        values.put("streamMode", command.streamMode());
        return values;
    }

    private String preview(String question) {
        if (question == null || question.length() <= 128) {
            return question;
        }
        return question.substring(0, 128);
    }

    private void requirePermission(OpsAdminContext admin) {
        if (!admin.hasPermission(
                PermissionCodeConstant.Admin.AI_OPERATIONS_EXECUTE
        )) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN);
        }
    }

    private void requireQueryPermission(OpsAdminContext admin) {
        if (!admin.hasPermission(
                PermissionCodeConstant.Admin.AI_OPERATIONS_QUERY
        )) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN);
        }
    }
}
