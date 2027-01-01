package com.campus.runner.modules.ai.operations.modelgateway;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.cache.AiCacheService;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.entity.AiModelConfig;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.mapper.AiModelConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * P16 模型配置唯一读取入口：Redis未命中后查询MySQL。
 */
@Component
@RequiredArgsConstructor
public class OpsAiModelProfileProvider {

    private final AiProperties aiProperties;
    private final AiCacheService aiCacheService;
    private final AiModelConfigMapper aiModelConfigMapper;

    public AiModelConfig loadEnabledProfile() {
        String profileCode = aiProperties.getOperations().getModelProfileCode();
        if (!StringUtils.hasText(profileCode)) {
            throw new BusinessException(OpsAiErrorCode.MODEL_PLAN_FAILED, "运营AI模型配置编码为空");
        }

        AiModelConfig config = aiCacheService.getModelConfig(profileCode.trim());
        if (config == null || isDeleted(config.getDeleted())) {
            config = aiModelConfigMapper.selectByProfileCode(profileCode.trim());
            if (config != null && !isDeleted(config.getDeleted())) {
                aiCacheService.putModelConfig(profileCode.trim(), config);
            }
        }

        if (config == null || isDeleted(config.getDeleted())) {
            throw new BusinessException(OpsAiErrorCode.MODEL_PLAN_FAILED, "运营AI模型配置不存在");
        }
        if (!Integer.valueOf(1).equals(config.getEnabled())) {
            throw new BusinessException(OpsAiErrorCode.MODEL_PLAN_FAILED, "运营AI模型配置未启用");
        }
        if (!StringUtils.hasText(config.getChatModel())) {
            throw new BusinessException(OpsAiErrorCode.MODEL_PLAN_FAILED, "运营AI聊天模型为空");
        }
        if (!StringUtils.hasText(config.getProvider())
                || !"DEEPSEEK".equalsIgnoreCase(config.getProvider().trim())) {
            throw new BusinessException(
                    OpsAiErrorCode.MODEL_PLAN_FAILED,
                    "当前DeepSeek客户端只支持provider=DEEPSEEK"
            );
        }
        return config;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && deleted != 0L;
    }
}
