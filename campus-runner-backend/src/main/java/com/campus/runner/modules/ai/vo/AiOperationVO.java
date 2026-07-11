package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P11 AI 通用操作结果 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiOperationVO {

    private Long bizId;

    private String bizCode;

    private String bizType;

    private Integer status;

    private String statusName;

    private Long operatorId;

    private LocalDateTime operationTime;

    private String operationDesc;
}