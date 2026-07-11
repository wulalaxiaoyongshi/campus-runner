package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 后台分页查询风控规则 DTO。
 */
@Data
public class RiskRulePageQueryDTO {

    @Min(value = 1, message = "pageNo最小为1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize最小为1")
    @Max(value = 100, message = "pageSize最大为100")
    private Long pageSize = 10L;

    private String ruleCode;

    private String ruleName;

    private String ruleCategory;

    private String triggerEventType;

    /**
     * 规则状态：0未启用，1启用，2停用。
     */
    private Integer ruleStatus;

    /**
     * 风险等级：1低，2中，3高，4严重。
     */
    private Integer riskLevel;
}