package com.campus.runner.modules.ai.operations.scope;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.operations.context.OpsAdminContext;
import com.campus.runner.modules.ai.support.OpsMetricDataScope;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * 管理端 school/campus 数据范围唯一入口。
 */
@Component
public class OpsMetricDataScopeResolver {

    public OpsMetricDataScope resolveRequired(
            OpsAdminContext admin,
            Long requestedSchoolId,
            Long requestedCampusId) {

        requireAdmin(admin);
        validatePositive(requestedSchoolId);
        validatePositive(requestedCampusId);

        if (!admin.superAdmin()) {
            if (admin.schoolId() == null || admin.campusId() == null) {
                throw new BusinessException(OpsAiErrorCode.DATA_SCOPE_FORBIDDEN);
            }
            if (requestedSchoolId != null
                    && !Objects.equals(requestedSchoolId, admin.schoolId())) {
                throw new BusinessException(OpsAiErrorCode.DATA_SCOPE_FORBIDDEN);
            }
            if (requestedCampusId != null
                    && !Objects.equals(requestedCampusId, admin.campusId())) {
                throw new BusinessException(OpsAiErrorCode.DATA_SCOPE_FORBIDDEN);
            }
            return OpsMetricDataScope.builder()
                    .schoolId(admin.schoolId())
                    .campusId(admin.campusId())
                    .build();
        }

        if (requestedSchoolId == null || requestedCampusId == null) {
            throw new BusinessException(
                    OpsAiErrorCode.DATA_SCOPE_FORBIDDEN,
                    "超级管理员执行运营AI查询时必须明确指定学校和校区"
            );
        }

        return OpsMetricDataScope.builder()
                .schoolId(requestedSchoolId)
                .campusId(requestedCampusId)
                .build();
    }

    public OpsMetricDataScope resolveUsingDefaults(
            OpsAdminContext admin,
            Long requestedSchoolId,
            Long requestedCampusId,
            Long defaultSchoolId,
            Long defaultCampusId) {
        Long schoolId = requestedSchoolId != null ? requestedSchoolId : defaultSchoolId;
        Long campusId = requestedCampusId != null ? requestedCampusId : defaultCampusId;
        return resolveRequired(admin, schoolId, campusId);
    }

    private void requireAdmin(OpsAdminContext admin) {
        if (admin == null || admin.adminId() == null) {
            throw new BusinessException(OpsAiErrorCode.DATA_SCOPE_FORBIDDEN);
        }
    }

    private void validatePositive(Long value) {
        if (value != null && value <= 0) {
            throw new BusinessException(OpsAiErrorCode.DATA_SCOPE_FORBIDDEN);
        }
    }
}
