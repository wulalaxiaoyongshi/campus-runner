package com.campus.runner.modules.ai.operations.model;

import lombok.Data;

import java.util.List;

/**
 * DeepSeek 规划阶段允许返回的唯一 JSON 结构。
 */
@Data
public class OpsAiPlannerModelResult {

    private List<String> metricCodes;

    private String chartType;

    private String analysisFocus;
}
