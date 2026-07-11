package com.campus.runner.modules.risk.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 风控规则 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskRuleVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String ruleCode;

    private String ruleName;

    private String ruleCategory;

    private String ruleCategoryName;

    private String triggerEventType;

    private String triggerEventTypeName;

    private Integer riskLevel;

    private String riskLevelName;

    private Integer riskScore;

    private Integer ruleStatus;

    private String ruleStatusName;

    private String conditionJson;

    private String actionJson;

    private Integer autoCreateCase;

    private String autoCreateCaseName;

    private Integer casePriority;

    private String casePriorityName;

    private String remark;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}