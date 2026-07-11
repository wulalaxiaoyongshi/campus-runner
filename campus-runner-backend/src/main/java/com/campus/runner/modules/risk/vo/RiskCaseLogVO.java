package com.campus.runner.modules.risk.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 风控案件日志 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskCaseLogVO {

    private Long id;

    private Long caseId;

    private String caseNo;

    private String actionType;

    private String actionTypeName;

    private Integer fromStatus;

    private String fromStatusName;

    private Integer toStatus;

    private String toStatusName;

    private Integer operatorType;

    private String operatorTypeName;

    private Long operatorId;

    private String actionDesc;

    private String actionDetail;

    private LocalDateTime createTime;
}