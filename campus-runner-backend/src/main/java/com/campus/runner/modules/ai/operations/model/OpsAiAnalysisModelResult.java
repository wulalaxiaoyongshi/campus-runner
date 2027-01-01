package com.campus.runner.modules.ai.operations.model;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * DeepSeek 分析阶段允许返回的唯一 JSON 结构。
 */
@Data
public class OpsAiAnalysisModelResult {

    private String answer;

    private BigDecimal confidence;

    private List<String> limitations;
}
