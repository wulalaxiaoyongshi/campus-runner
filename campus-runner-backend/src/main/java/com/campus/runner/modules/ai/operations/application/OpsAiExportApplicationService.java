package com.campus.runner.modules.ai.operations.application;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.dto.OpsAiExportRequest;
import com.campus.runner.modules.ai.entity.AiOpsQuery;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.enums.OpsAiExportFormatEnum;
import com.campus.runner.modules.ai.enums.OpsAiQueryStatusEnum;
import com.campus.runner.modules.ai.operations.audit.OpsAiAuditService;
import com.campus.runner.modules.ai.operations.context.OpsAdminContext;
import com.campus.runner.modules.ai.operations.context.OpsAdminContextService;
import com.campus.runner.modules.ai.operations.persistence.OpsAiExportPersistenceService;
import com.campus.runner.modules.ai.operations.support.OpsAiHashService;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestMetadata;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestMetadataFactory;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestValidator;
import com.campus.runner.modules.ai.vo.AsyncJobSummaryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OpsAiExportApplicationService {

    private final OpsAdminContextService adminContextService;
    private final OpsAiQueryApplicationService queryApplicationService;
    private final OpsAiRequestValidator requestValidator;
    private final OpsAiHashService hashService;
    private final OpsAiExportPersistenceService persistenceService;
    private final OpsAiAuditService auditService;
    private final OpsAiRequestMetadataFactory metadataFactory;

    public AsyncJobSummaryVO createJob(
            Long queryId,
            String idempotencyKey,
            OpsAiExportRequest request) {
        OpsAdminContext admin = adminContextService.current();
        if (!admin.hasPermission(
                PermissionCodeConstant.Admin.AI_OPERATIONS_EXPORT
        )) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN);
        }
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
        String format = OpsAiExportFormatEnum.normalize(
                request.getFormat()
        );
        if (format == null) {
            throw new BusinessException(
                    OpsAiErrorCode.UNSUPPORTED_EXPORT_FORMAT
            );
        }
        AiOpsQuery query = queryApplicationService.loadVisibleQuery(
                queryId,
                admin
        );
        if (!OpsAiQueryStatusEnum.SUCCESS.getCode()
                .equals(query.getStatus())) {
            throw new BusinessException(
                    OpsAiErrorCode.EXPORT_QUERY_NOT_READY
            );
        }

        boolean includeChart = Boolean.TRUE.equals(
                request.getIncludeChart()
        );
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", "OPS_AI_EXPORT");
        payload.put("adminId", admin.adminId());
        payload.put("queryId", queryId);
        payload.put("requestId", canonicalRequestId);
        payload.put("format", format);
        payload.put("includeChart", includeChart);
        String requestHash = hashService.sha256(payload);
        OpsAiRequestMetadata metadata = metadataFactory.capture();

        try {
            AsyncJobSummaryVO result =
                    persistenceService.createIdempotently(
                            query,
                            admin.adminId(),
                            canonicalRequestId,
                            canonicalRequestId,
                            requestHash,
                            format,
                            includeChart,
                            metadata.traceId()
                    );
            auditService.recordSuccess(
                    admin,
                    query.getSchoolId(),
                    query.getCampusId(),
                    "创建运营AI导出任务",
                    result.getJobId(),
                    query.getQueryNo(),
                    payload,
                    Map.of(
                            "jobId", result.getJobId(),
                            "status", result.getStatus()
                    ),
                    metadata
            );
            return result;
        } catch (RuntimeException exception) {
            auditService.recordFailure(
                    admin,
                    query.getSchoolId(),
                    query.getCampusId(),
                    "创建运营AI导出任务",
                    null,
                    query.getQueryNo(),
                    payload,
                    exception,
                    metadata
            );
            throw exception;
        }
    }
}
