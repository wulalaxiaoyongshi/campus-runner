package com.campus.runner.modules.review.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 信用规则 VO。
 */
@Data
@Builder
public class CreditRuleVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String ruleCode;

    private String ruleName;

    private String scene;

    private String sceneText;

    private Integer subjectRole;

    private String subjectRoleText;

    private Integer minRating;

    private Integer maxRating;

    private Integer changeScore;

    private Integer dailyLimit;

    private Integer ruleStatus;

    private String ruleStatusText;

    private String remark;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}