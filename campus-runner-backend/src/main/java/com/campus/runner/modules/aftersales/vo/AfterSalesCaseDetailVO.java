package com.campus.runner.modules.aftersales.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 售后案件详情 VO。
 */
@Data
@Builder
public class AfterSalesCaseDetailVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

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

    /**
     * 用户可见或后台可见时间线，由 Service 根据端侧决定。
     */
    private List<AfterSalesTimelineVO> timelines;

    /**
     * 后台备注。
     *
     * App 端详情一般不返回后台内部备注；
     * Admin 端详情返回全部备注。
     */
    private List<AfterSalesNoteVO> notes;

    /**
     * 来源业务详情。
     *
     * 可能是投诉详情、退款详情、取消申请详情、评价申诉详情。
     */
    private Object sourceDetail;
}