package com.campus.runner.modules.aftersales.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 售后案件分页 VO。
 */
@Data
@Builder
public class AfterSalesCasePageVO {

    private Long id;

    private String caseNo;

    private Integer caseType;

    private String caseTypeText;

    private String sourceType;

    private String sourceTypeText;

    private Long sourceId;

    private String sourceNo;

    private Long orderId;

    private String orderNo;

    private Long applicantId;

    private Integer applicantRole;

    private String applicantRoleText;

    private String applicantName;

    private Long respondentId;

    private Integer respondentRole;

    private String respondentRoleText;

    private String respondentName;

    private String title;

    private String description;

    private Integer caseStatus;

    private String caseStatusText;

    private Integer priority;

    private String priorityText;

    private Long assigneeAdminId;

    private String assigneeAdminName;

    private LocalDateTime slaDeadline;

    private LocalDateTime resolvedTime;

    private LocalDateTime closedTime;

    private String closeReason;

    private String lastEventType;

    private LocalDateTime lastEventTime;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}