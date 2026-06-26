package com.campus.runner.modules.aftersales.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * App 端投诉详情 VO。
 */
@Data
@Builder
public class ComplaintDetailVO {

    private Long id;

    private String complaintNo;

    private Long orderId;

    private String orderNo;

    private Long complainantId;

    private Integer complainantRole;

    private String complainantRoleText;

    private Long respondentId;

    private Integer respondentRole;

    private String respondentRoleText;

    private Integer complaintType;

    private String complaintTypeText;

    private Integer complaintStatus;

    private String complaintStatusText;

    private String title;

    private String content;

    private String handleResult;

    private Long handlerAdminId;

    private String handlerAdminName;

    private LocalDateTime handleTime;

    private Long afterSalesCaseId;

    private String afterSalesCaseNo;

    private Integer afterSalesCaseStatus;

    private String afterSalesCaseStatusText;

    private List<ComplaintEvidenceVO> evidences;

    private List<AfterSalesTimelineVO> timelines;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}