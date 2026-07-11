package com.campus.runner.modules.risk.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 风控申诉 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskAppealVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String appealNo;

    private String requestId;

    private Long userId;

    private Long riskCaseId;

    private String riskCaseNo;

    private Long riskEventId;

    private String riskEventNo;

    private String appealType;

    private String appealReason;

    private String evidenceFileIds;

    private Integer appealStatus;

    private String appealStatusName;

    private Long handleAdminId;

    private LocalDateTime handleTime;

    private String handleResult;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}