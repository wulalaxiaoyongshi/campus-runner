package com.campus.runner.modules.ai.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.ai.dto.AiModelConfigUpdateDTO;
import com.campus.runner.modules.ai.dto.AiToolCallLogPageQueryDTO;
import com.campus.runner.modules.ai.dto.AiToolUpdateDTO;
import com.campus.runner.modules.ai.service.AdminAiConfigService;
import com.campus.runner.modules.ai.vo.AiModelConfigVO;
import com.campus.runner.modules.ai.vo.AiToolCallLogVO;
import com.campus.runner.modules.ai.vo.AiToolDefinitionVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;


/**
 * P11 后台 AI 配置 Controller。
 *
 * 本 Controller 对应 AdminAiConfig 5 个接口：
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
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/ai")
public class AdminAiConfigController {

    private final AdminAiConfigService adminAiConfigService;

    /**
     * 查询 AI 模型配置。
     *
     * 示例：
     * GET /admin-api/v1/ai/model-config/customer_service
     * GET /admin-api/v1/ai/model-config/rag_qa
     * GET /admin-api/v1/ai/model-config/complaint_analysis
     * GET /admin-api/v1/ai/model-config/order_draft
     * GET /admin-api/v1/ai/model-config/ops_assistant
     */
    @GetMapping("/model-config/{profileCode}")
    public Result<AiModelConfigVO> getModelConfig(
            @PathVariable String profileCode) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_MODEL_CONFIG_QUERY
        );

        return Result.success(
                adminAiConfigService.getModelConfig(
                        profileCode
                )
        );
    }

    /**
     * 修改 AI 模型配置。
     *
     * PUT /admin-api/v1/ai/model-config/{profileCode}
     *
     * 写接口：
     * 1. 必须携带 requestId；
     * 2. 必须携带 version；
     * 3. 后端使用幂等 + 乐观锁；
     * 4. secretRef 只保存密钥引用名，不保存真实 API Key。
     */
    @PutMapping("/model-config/{profileCode}")
    public Result<AiModelConfigVO> updateModelConfig(
            @PathVariable String profileCode,
            @Valid @RequestBody AiModelConfigUpdateDTO updateDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_MODEL_CONFIG_UPDATE
        );

        return Result.success(
                adminAiConfigService.updateModelConfig(
                        profileCode,
                        updateDTO
                )
        );
    }

    /**
     * 分页查询 AI 工具调用日志。
     *
     * GET /admin-api/v1/ai/tool-call-logs
     *
     * 常用筛选参数：
     * pageNo
     * pageSize
     * toolCallId
     * sessionId
     * messageId
     * userId
     * adminId
     * scene
     * toolName
     * callStatus
     * traceId
     * beginTime
     * endTime
     */
    @GetMapping("/tool-call-logs")
    public Result<PageResult<AiToolCallLogVO>> pageToolCallLogs(
            @Valid @ModelAttribute AiToolCallLogPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_TOOL_CALL_LOG_QUERY
        );

        return Result.success(
                adminAiConfigService.pageToolCallLogs(
                        queryDTO
                )
        );
    }

    /**
     * 查询 AI 工具白名单。
     *
     * GET /admin-api/v1/ai/tools
     *
     * 返回系统允许 AI 调用的工具配置。
     * 第一版建议只启用低风险只读工具。
     */
    @GetMapping("/tools")
    public Result<List<AiToolDefinitionVO>> listTools() {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_TOOL_QUERY
        );

        return Result.success(
                adminAiConfigService.listTools()
        );
    }

    /**
     * 修改 AI 工具启用配置。
     *
     * PUT /admin-api/v1/ai/tools/{toolName}
     *
     * 写接口：
     * 1. 必须携带 requestId；
     * 2. 必须携带 version；
     * 3. 后端使用幂等 + 乐观锁；
     * 4. inputSchemaJson 必须是合法 JSON；
     * 5. 修改后会清理 Redis 工具缓存。
     */
    @PutMapping("/tools/{toolName}")
    public Result<AiToolDefinitionVO> updateTool(
            @PathVariable String toolName,
            @Valid @RequestBody AiToolUpdateDTO updateDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AI_TOOL_UPDATE
        );

        return Result.success(
                adminAiConfigService.updateTool(
                        toolName,
                        updateDTO
                )
        );
    }
}