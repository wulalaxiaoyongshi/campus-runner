package com.campus.runner.modules.ai.operations.metric;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.cache.AiCacheService;
import com.campus.runner.modules.ai.entity.AiToolDefinition;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.mapper.AiToolDefinitionMapper;
import com.campus.runner.modules.ai.operations.context.OpsAdminContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OpsMetricToolGuard {

    public static final String TOOL_NAME = "ops_metric_query";
    private static final Integer ENABLED = 1;

    private final AiCacheService aiCacheService;
    private final AiToolDefinitionMapper toolDefinitionMapper;

    public void assertAllowed(OpsAdminContext admin, String requiredPermission) {
        if (admin == null || admin.adminId() == null) {
            throw new BusinessException(ErrorCodeEnum.UNAUTHORIZED);
        }
        if (!admin.hasPermission(requiredPermission)) {
            throw new BusinessException(OpsAiErrorCode.METRIC_PERMISSION_FORBIDDEN);
        }

        AiToolDefinition tool = aiCacheService.getTool(TOOL_NAME);
        if (tool == null) {
            tool = toolDefinitionMapper.selectByToolName(TOOL_NAME);
            if (tool != null) {
                aiCacheService.putTool(TOOL_NAME, tool);
            }
        }
        if (tool == null || isDeleted(tool.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_NOT_FOUND,
                    "运营指标查询工具未配置"
            );
        }
        if (!ENABLED.equals(tool.getEnabled())) {
            throw new BusinessException(ErrorCodeEnum.AI_TOOL_DISABLED);
        }
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && deleted != 0L;
    }
}
