package com.campus.runner.modules.ai.operations.application;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.operations.assembler.OpsAiQueryViewAssembler;
import com.campus.runner.modules.ai.operations.context.OpsAdminContext;
import com.campus.runner.modules.ai.operations.context.OpsAdminContextService;
import com.campus.runner.modules.ai.support.OpsMetricRegistry;
import com.campus.runner.modules.ai.vo.MetricDefinitionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OpsMetricCatalogApplicationService {

    private final OpsAdminContextService adminContextService;
    private final OpsMetricRegistry metricRegistry;
    private final OpsAiQueryViewAssembler assembler;

    public List<MetricDefinitionVO> listMetricCatalog() {
        OpsAdminContext admin = adminContextService.current();
        requirePermission(admin, PermissionCodeConstant.Admin.AI_OPERATIONS_QUERY);
        return metricRegistry.list()
                .stream()
                .filter(item -> admin.hasPermission(
                        item.getRequiredPermission()
                ))
                .map(assembler::toMetricDefinition)
                .toList();
    }

    private void requirePermission(OpsAdminContext admin, String permission) {
        if (!admin.hasPermission(permission)) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN);
        }
    }
}
