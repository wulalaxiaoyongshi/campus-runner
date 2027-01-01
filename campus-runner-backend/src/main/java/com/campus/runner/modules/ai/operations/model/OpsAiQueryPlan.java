package com.campus.runner.modules.ai.operations.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 经后端校验后的运营指标查询计划。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsAiQueryPlan {

    private List<String> metricCodes;

    /**
     * AUTO/TABLE/LINE/BAR/PIE/NONE。
     */
    private String chartType;

    /**
     * 只描述应关注的分析方向，不包含模型隐式推理过程。
     */
    private String analysisFocus;
}
