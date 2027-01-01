package com.campus.runner.modules.ai.operations.audit;

import com.campus.runner.modules.admin.port.ai.OpsAdminAuditCommand;
import com.campus.runner.modules.admin.port.ai.OpsAdminAuditPort;
import com.campus.runner.modules.ai.operations.context.OpsAdminContext;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestMetadata;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class OpsAiAuditService {

    public static final String MODULE_NAME = "运营数据AI助手";

    private final OpsAdminAuditPort auditPort;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            rollbackFor = Exception.class
    )
    public void recordSuccess(
            OpsAdminContext admin,
            Long schoolId,
            Long campusId,
            String operationType,
            Long bizId,
            String bizNo,
            Object requestSummary,
            Object responseSummary,
            OpsAiRequestMetadata metadata) {
        safeRecord(build(
                admin,
                schoolId,
                campusId,
                operationType,
                bizId,
                bizNo,
                requestSummary,
                responseSummary,
                1,
                null,
                metadata
        ));
    }

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            rollbackFor = Exception.class
    )
    public void recordFailure(
            OpsAdminContext admin,
            Long schoolId,
            Long campusId,
            String operationType,
            Long bizId,
            String bizNo,
            Object requestSummary,
            Throwable exception,
            OpsAiRequestMetadata metadata) {
        safeRecord(build(
                admin,
                schoolId,
                campusId,
                operationType,
                bizId,
                bizNo,
                requestSummary,
                null,
                0,
                sanitizeError(exception),
                metadata
        ));
    }

    private OpsAdminAuditCommand build(
            OpsAdminContext admin,
            Long schoolId,
            Long campusId,
            String operationType,
            Long bizId,
            String bizNo,
            Object requestSummary,
            Object responseSummary,
            Integer successFlag,
            String errorMessage,
            OpsAiRequestMetadata metadata) {
        Long safeSchoolId = schoolId != null
                ? schoolId
                : admin.schoolId();
        Long safeCampusId = campusId != null
                ? campusId
                : admin.campusId();
        return new OpsAdminAuditCommand(
                safeSchoolId == null ? 1L : safeSchoolId,
                safeCampusId == null ? 1L : safeCampusId,
                admin.adminId(),
                admin.username() == null ? "UNKNOWN" : admin.username(),
                MODULE_NAME,
                operationType,
                bizId,
                truncate(bizNo, 64),
                metadata == null ? null : metadata.requestMethod(),
                metadata == null ? null : truncate(metadata.requestUri(), 512),
                metadata == null ? null : truncate(metadata.requestIp(), 64),
                json(requestSummary),
                json(responseSummary),
                successFlag,
                truncate(errorMessage, 1000),
                metadata == null ? null : truncate(metadata.traceId(), 128),
                LocalDateTime.now(clock)
        );
    }

    /**
     * 审计失败不回滚已经完成的运营查询，但必须输出错误日志和监控告警。
     */
    private void safeRecord(OpsAdminAuditCommand command) {
        try {
            auditPort.record(command);
        } catch (RuntimeException exception) {
            log.error(
                    "运营AI管理员审计日志写入失败, operationType={}, bizId={}, traceId={}",
                    command.operationType(),
                    command.bizId(),
                    command.traceId(),
                    exception
            );
        }
    }

    private String json(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            return "{\"serializeError\":true}";
        }
    }

    private String sanitizeError(Throwable exception) {
        if (exception == null || exception.getMessage() == null) {
            return "unknown error";
        }
        return exception.getMessage()
                .replaceAll("(?i)(api[-_ ]?key|token|secret)\\s*[:=]\\s*[^,;\\s]+", "$1=***")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
