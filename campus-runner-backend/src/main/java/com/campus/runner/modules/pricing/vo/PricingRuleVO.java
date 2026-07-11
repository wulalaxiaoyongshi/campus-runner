package com.campus.runner.modules.pricing.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 定价规则返回对象。
 */
@Data
public class PricingRuleVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String ruleCode;

    private String ruleName;

    /**
     * 规则类型编码。
     */
    private Integer ruleType;

    /**
     * 规则类型名称。
     */
    private String ruleTypeName;

    private Integer priority;

    private String conditionJson;

    /**
     * 计算方式编码。
     */
    private Integer calculationType;

    /**
     * 计算方式名称。
     */
    private String calculationTypeName;

    private BigDecimal calculationValue;

    private BigDecimal minAmount;

    private BigDecimal maxAmount;

    /**
     * 是否启用：0禁用，1启用。
     */
    private Integer enabled;

    private String enabledName;

    private LocalDateTime effectiveStartTime;

    private LocalDateTime effectiveEndTime;

    private String description;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}