package com.campus.runner.modules.ai.operations.application;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.dto.OpsAiQueryFeedbackRequest;
import com.campus.runner.modules.ai.entity.AiOpsQuery;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.enums.OpsAiFeedbackTypeEnum;
import com.campus.runner.modules.ai.operations.audit.OpsAiAuditService;
import com.campus.runner.modules.ai.operations.persistence.OpsAiFeedbackPersistenceService;
import com.campus.runner.modules.ai.operations.context.OpsAdminContext;
import com.campus.runner.modules.ai.operations.context.OpsAdminContextService;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestMetadata;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestMetadataFactory;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OpsAiFeedbackApplicationService {

    private final OpsAdminContextService adminContextService;
    private final OpsAiQueryApplicationService queryApplicationService;
    private final OpsAiFeedbackPersistenceService persistenceService;
    private final OpsAiRequestValidator requestValidator;
    private final OpsAiAuditService auditService;
    private final OpsAiRequestMetadataFactory metadataFactory;

    public Boolean feedback(
            Long queryId,
            OpsAiQueryFeedbackRequest request) {
        OpsAdminContext admin = adminContextService.current();
        if (!admin.hasPermission(
                PermissionCodeConstant.Admin.AI_OPERATIONS_QUERY
        )) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN);
        }
        if (request == null
                || !OpsAiFeedbackTypeEnum.isValid(
                request.getFeedbackType()
        )) {
            throw new BusinessException(
                    OpsAiErrorCode.FEEDBACK_TYPE_INVALID
            );
        }

        AiOpsQuery query = queryApplicationService.loadVisibleQuery(
                queryId,
                admin
        );
        String comment = requestValidator.normalizeNullableText(
                request.getComment(),
                1000
        );
        OpsAiRequestMetadata metadata = metadataFactory.capture();
        Map<String, Object> requestSummary = new LinkedHashMap<>();
        requestSummary.put(
                "feedbackType",
                OpsAiFeedbackTypeEnum.normalize(
                        request.getFeedbackType()
                )
        );
        requestSummary.put("commentLength", comment == null ? 0 : comment.length());

        try {
            persistenceService.upsert(
                    queryId,
                    admin.adminId(),
                    OpsAiFeedbackTypeEnum.normalize(
                            request.getFeedbackType()
                    ),
                    comment
            );
            auditService.recordSuccess(
                    admin,
                    query.getSchoolId(),
                    query.getCampusId(),
                    "提交运营AI反馈",
                    queryId,
                    query.getQueryNo(),
                    requestSummary,
                    Map.of("updated", true),
                    metadata
            );
            return Boolean.TRUE;
        } catch (RuntimeException exception) {
            auditService.recordFailure(
                    admin,
                    query.getSchoolId(),
                    query.getCampusId(),
                    "提交运营AI反馈",
                    queryId,
                    query.getQueryNo(),
                    requestSummary,
                    exception,
                    metadata
            );
            throw exception;
        }
    }

}
