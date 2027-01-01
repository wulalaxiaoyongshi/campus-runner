package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 对外展示的脱敏工具调用摘要。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiToolCallVO {

    private String toolCallId;
    private String toolName;
    private String status;
    private Map<String, Object> argumentsSummary;
    private Map<String, Object> resultSummary;
    private Long durationMs;
    private String errorMessage;
}
