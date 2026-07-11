package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台新增风控规则 DTO。
 */
@Data
public class RiskRuleCreateDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @NotBlank(message = "规则编码不能为空")
    @Size(max = 64, message = "规则编码长度不能超过64位")
    private String ruleCode;

    @NotBlank(message = "规则名称不能为空")
    @Size(max = 128, message = "规则名称长度不能超过128位")
    private String ruleName;

    @NotBlank(message = "规则分类不能为空")
    @Size(max = 64, message = "规则分类长度不能超过64位")
    private String ruleCategory;

    @NotBlank(message = "触发事件类型不能为空")
    @Size(max = 64, message = "触发事件类型长度不能超过64位")
    private String triggerEventType;

    @NotNull(message = "风险等级不能为空")
    private Integer riskLevel;

    @NotNull(message = "风险分值不能为空")
    @Min(value = 0, message = "风险分值不能小于0")
    @Max(value = 100, message = "风险分值不能大于100")
    private Integer riskScore;

    @NotNull(message = "规则状态不能为空")
    private Integer ruleStatus;

    @NotBlank(message = "规则条件JSON不能为空")
    private String conditionJson;

    @NotBlank(message = "规则动作JSON不能为空")
    private String actionJson;

    /**
     * 是否自动创建案件：0否，1是。
     */
    @NotNull(message = "是否自动创建案件不能为空")
    private Integer autoCreateCase;

    /**
     * 案件优先级：1低，2中，3高，4紧急。
     */
    @NotNull(message = "案件优先级不能为空")
    private Integer casePriority;

    @Size(max = 500, message = "备注长度不能超过500位")
    private String remark;
}