package com.campus.runner.modules.review.vo;

import lombok.Builder;
import lombok.Data;

/**
 * 信用等级说明 VO。
 */
@Data
@Builder
public class CreditLevelRuleVO {

    private String levelCode;

    private String levelText;

    private Integer minScore;

    private Integer maxScore;

    private String description;
}