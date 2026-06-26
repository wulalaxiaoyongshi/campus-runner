package com.campus.runner.modules.aftersales.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * App 端投诉分页 VO。
 */
@Data
@Builder
public class ComplaintPageVO {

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

    private Long afterSalesCaseId;

    private String afterSalesCaseNo;

    private Integer afterSalesCaseStatus;

    private String afterSalesCaseStatusText;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}