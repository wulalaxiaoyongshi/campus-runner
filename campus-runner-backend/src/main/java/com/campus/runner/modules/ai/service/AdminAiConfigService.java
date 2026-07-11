package com.campus.runner.modules.ai.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.ai.dto.AiModelConfigUpdateDTO;
import com.campus.runner.modules.ai.dto.AiToolCallLogPageQueryDTO;
import com.campus.runner.modules.ai.dto.AiToolUpdateDTO;
import com.campus.runner.modules.ai.vo.AiModelConfigVO;
import com.campus.runner.modules.ai.vo.AiToolCallLogVO;
import com.campus.runner.modules.ai.vo.AiToolDefinitionVO;

import java.util.List;

/**
 * P11 后台 AI 配置 Service。
 *
 * 覆盖 AdminAiConfig 5 个接口：
 *
 * 1. 查询 AI 模型配置
 * GET /admin-api/v1/ai/model-config/{profileCode}
 *
 * 2. 修改 AI 模型配置
 * PUT /admin-api/v1/ai/model-config/{profileCode}
 *
 * 3. 分页查询 AI 工具调用日志
 * GET /admin-api/v1/ai/tool-call-logs
 *
 * 4. 查询 AI 工具白名单
 * GET /admin-api/v1/ai/tools
 *
 * 5. 修改 AI 工具启用配置
 * PUT /admin-api/v1/ai/tools/{toolName}
 */
public interface AdminAiConfigService {

    /**
     * 查询 AI 模型配置。
     */
    AiModelConfigVO getModelConfig(
            String profileCode
    );

    /**
     * 修改 AI 模型配置。
     */
    AiModelConfigVO updateModelConfig(
            String profileCode,
            AiModelConfigUpdateDTO updateDTO
    );

    /**
     * 分页查询 AI 工具调用日志。
     */
    PageResult<AiToolCallLogVO> pageToolCallLogs(
            AiToolCallLogPageQueryDTO queryDTO
    );

    /**
     * 查询 AI 工具白名单。
     */
    List<AiToolDefinitionVO> listTools();

    /**
     * 修改 AI 工具启用配置。
     */
    AiToolDefinitionVO updateTool(
            String toolName,
            AiToolUpdateDTO updateDTO
    );
}