package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * P11 后台分页查询 AI 工具调用日志 DTO。
 *
 * 对应接口：
 * GET /admin-api/v1/ai/tool-call-logs
 */
@Data
public class AiToolCallLogPageQueryDTO {

    @Min(value = 1, message = "pageNo最小为1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize最小为1")
    @Max(value = 100, message = "pageSize最大为100")
    private Long pageSize = 10L;

    /**
     * 工具调用 ID。
     */
    private String toolCallId;

    /**
     * 会话 ID。
     */
    private Long sessionId;

    /**
     * 消息 ID。
     */
    private Long messageId;

    /**
     * 小程序用户 ID。
     */
    private Long userId;

    /**
     * 后台管理员 ID。
     */
    private Long adminId;

    /**
     * AI 场景。
     */
    private String scene;

    /**
     * 工具名称。
     */
    private String toolName;

    /**
     * 调用状态：
     * 0处理中，1成功，2失败，3超时，4拒绝。
     */
    private Integer callStatus;

    /**
     * traceId。
     */
    private String traceId;

    private LocalDateTime beginTime;

    private LocalDateTime endTime;
}