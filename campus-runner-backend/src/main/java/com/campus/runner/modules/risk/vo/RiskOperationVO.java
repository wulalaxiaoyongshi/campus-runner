package com.campus.runner.modules.risk.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P09 风控通用操作结果 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskOperationVO {

    private Long bizId;

    private String bizNo;

    private String bizType;

    private Integer status;

    private String statusName;

    private Long operatorId;

    private LocalDateTime operationTime;

    private String operationDesc;
}