package com.campus.runner.modules.aftersales.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 售后操作结果 VO。
 */
@Data
@Builder
public class AfterSalesOperationResultVO {

    private Long caseId;

    private String caseNo;

    private Integer beforeStatus;

    private String beforeStatusText;

    private Integer afterStatus;

    private String afterStatusText;

    private Integer version;

    private LocalDateTime operationTime;

    private String message;
}