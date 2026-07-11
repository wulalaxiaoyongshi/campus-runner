package com.campus.runner.modules.risk.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 风控案件 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskCaseVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String caseNo;

    private Long sourceEventId;

    private String sourceEventNo;

    private Integer subjectType;

    private String subjectTypeName;

    private Long userId;

    private Long runnerId;

    private Long orderId;

    private String orderNo;

    private String deviceFingerprint;

    private String caseTitle;

    private String caseDesc;

    private Integer riskLevel;

    private String riskLevelName;

    private Integer riskScore;

    private Integer casePriority;

    private String casePriorityName;

    private Integer caseStatus;

    private String caseStatusName;

    private Long assignedAdminId;

    private LocalDateTime assignedTime;

    private Long handleAdminId;

    private LocalDateTime handleTime;

    private String handleAction;

    private String handleActionName;

    private String handleResult;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}