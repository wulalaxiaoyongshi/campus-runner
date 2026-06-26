package com.campus.runner.modules.aftersales.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 售后案件创建结果 VO。
 */
@Data
@Builder
public class AfterSalesCaseCreateResultVO {

    private Long caseId;

    private String caseNo;

    private Integer caseType;

    private String caseTypeText;

    private String sourceType;

    private Long sourceId;

    private String sourceNo;

    private Long orderId;

    private String orderNo;

    private Integer caseStatus;

    private String caseStatusText;

    private Integer priority;

    private String priorityText;

    /**
     * 是否本次新创建。
     */
    private Boolean created;

    /**
     * 是否命中已有案件。
     */
    private Boolean existed;

    private LocalDateTime createTime;

    private String message;
}