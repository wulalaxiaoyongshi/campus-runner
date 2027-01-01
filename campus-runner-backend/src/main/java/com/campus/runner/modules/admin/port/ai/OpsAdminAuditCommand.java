package com.campus.runner.modules.admin.port.ai;

import java.time.LocalDateTime;

public record OpsAdminAuditCommand(
        Long schoolId,
        Long campusId,
        Long adminId,
        String adminUsername,
        String moduleName,
        String operationType,
        Long bizId,
        String bizNo,
        String requestMethod,
        String requestUri,
        String requestIp,
        String requestParam,
        String responseResult,
        Integer successFlag,
        String errorMessage,
        String traceId,
        LocalDateTime operationTime) {
}
