package com.campus.runner.modules.ai.operations.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.dto.OpsAiSessionCreateRequest;
import com.campus.runner.modules.ai.dto.OpsAiSessionPageQueryDTO;
import com.campus.runner.modules.ai.entity.AiSession;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.enums.OpsAiSessionStatusEnum;
import com.campus.runner.modules.ai.mapper.AiSessionMapper;
import com.campus.runner.modules.ai.operations.assembler.OpsAiQueryViewAssembler;
import com.campus.runner.modules.ai.operations.audit.OpsAiAuditService;
import com.campus.runner.modules.ai.operations.context.OpsAdminContext;
import com.campus.runner.modules.ai.operations.context.OpsAdminContextService;
import com.campus.runner.modules.ai.operations.scope.OpsMetricDataScopeResolver;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestMetadata;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestMetadataFactory;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestValidator;
import com.campus.runner.modules.ai.support.AiCustomerServiceNoGenerator;
import com.campus.runner.modules.ai.support.OpsMetricDataScope;
import com.campus.runner.modules.ai.vo.OpsAiSessionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class OpsAiSessionApplicationService {

    public static final String SCENE = "OPS_ASSISTANT";

    private final OpsAdminContextService adminContextService;
    private final OpsMetricDataScopeResolver dataScopeResolver;
    private final AiSessionMapper sessionMapper;
    private final AiProperties aiProperties;
    private final OpsAiRequestValidator requestValidator;
    private final OpsAiQueryViewAssembler assembler;
    private final OpsAiAuditService auditService;
    private final OpsAiRequestMetadataFactory metadataFactory;

    public OpsAiSessionVO createSession(
            OpsAiSessionCreateRequest request) {
        OpsAdminContext admin = adminContextService.current();
        requirePermission(admin);
        OpsAiRequestMetadata metadata = metadataFactory.capture();

        Long requestedSchoolId = request == null
                ? null
                : request.getDefaultSchoolId();
        Long requestedCampusId = request == null
                ? null
                : request.getDefaultCampusId();
        OpsMetricDataScope scope = dataScopeResolver.resolveRequired(
                admin,
                requestedSchoolId,
                requestedCampusId
        );

        try {
            AiSession session = new AiSession();
            session.setSchoolId(scope.getSchoolId());
            session.setCampusId(scope.getCampusId());
            session.setSessionNo(
                    AiCustomerServiceNoGenerator.sessionNo()
            );
            session.setAdminId(admin.adminId());
            session.setScene(SCENE);
            session.setSessionStatus(
                    OpsAiSessionStatusEnum.ACTIVE.getDbCode()
            );
            session.setTitle(defaultTitle(
                    request == null ? null : request.getTitle()
            ));
            session.setModelProfile(requireModelProfile());
            session.setHumanStatus(0);
            session.setVersion(0);
            sessionMapper.insert(session);

            OpsAiSessionVO result = assembler.toSession(session);
            auditService.recordSuccess(
                    admin,
                    scope.getSchoolId(),
                    scope.getCampusId(),
                    "创建运营AI会话",
                    session.getId(),
                    session.getSessionNo(),
                    Map.of(
                            "title", session.getTitle(),
                            "schoolId", scope.getSchoolId(),
                            "campusId", scope.getCampusId()
                    ),
                    Map.of("sessionId", session.getId()),
                    metadata
            );
            return result;
        } catch (RuntimeException exception) {
            auditService.recordFailure(
                    admin,
                    scope.getSchoolId(),
                    scope.getCampusId(),
                    "创建运营AI会话",
                    null,
                    null,
                    Map.of(
                            "schoolId", scope.getSchoolId(),
                            "campusId", scope.getCampusId()
                    ),
                    exception,
                    metadata
            );
            throw exception;
        }
    }

    public PageResult<OpsAiSessionVO> pageSessions(
            OpsAiSessionPageQueryDTO query) {
        OpsAdminContext admin = adminContextService.current();
        requirePermission(admin);
        long pageNo = query == null || query.getPageNo() == null
                ? 1L
                : query.getPageNo();
        long pageSize = query == null || query.getPageSize() == null
                ? 10L
                : Math.min(query.getPageSize(), 100L);

        LambdaQueryWrapper<AiSession> wrapper =
                new LambdaQueryWrapper<AiSession>()
                        .eq(AiSession::getScene, SCENE)
                        .eq(AiSession::getAdminId, admin.adminId())
                        .orderByDesc(AiSession::getUpdateTime)
                        .orderByDesc(AiSession::getId);

        IPage<AiSession> page = sessionMapper.selectPage(
                new Page<>(pageNo, pageSize),
                wrapper
        );
        return PageResult.of(
                page.getRecords()
                        .stream()
                        .map(assembler::toSession)
                        .toList(),
                page.getTotal(),
                pageNo,
                pageSize
        );
    }

    public OpsAiSessionVO getSession(Long sessionId) {
        OpsAdminContext admin = adminContextService.current();
        requirePermission(admin);
        return assembler.toSession(
                requireOwnedSession(sessionId, admin)
        );
    }

    public AiSession requireOwnedActiveSession(
            Long sessionId,
            OpsAdminContext admin) {
        AiSession session = requireOwnedSession(sessionId, admin);
        if (!OpsAiSessionStatusEnum.isActive(
                session.getSessionStatus()
        )) {
            throw new BusinessException(
                    OpsAiErrorCode.SESSION_STATUS_NOT_ALLOWED
            );
        }
        return session;
    }

    private AiSession requireOwnedSession(
            Long sessionId,
            OpsAdminContext admin) {
        if (sessionId == null || sessionId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "sessionId不合法"
            );
        }
        AiSession session = sessionMapper.selectOwnedSession(
                sessionId,
                admin.adminId(),
                SCENE
        );
        if (session == null) {
            throw new BusinessException(
                    OpsAiErrorCode.SESSION_NOT_FOUND
            );
        }
        return session;
    }

    private String requireModelProfile() {
        String value = aiProperties.getOperations().getModelProfileCode();
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(
                    OpsAiErrorCode.MODEL_PLAN_FAILED,
                    "运营AI模型配置编码为空"
            );
        }
        return value.trim();
    }

    private String defaultTitle(String value) {
        String title = requestValidator.normalizeNullableText(
                value,
                100
        );
        return title == null ? "运营分析会话" : title;
    }

    private void requirePermission(OpsAdminContext admin) {
        if (!admin.hasPermission(
                PermissionCodeConstant.Admin.AI_OPERATIONS_QUERY
        )) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN);
        }
    }
}
