package com.campus.runner.modules.review.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 信用流水 VO。
 */
@Data
@Builder
public class CreditRecordVO {

    private Long id;

    private String recordNo;

    private Long userId;

    private String userName;

    private Integer subjectRole;

    private String subjectRoleText;

    private String ruleCode;

    private Integer changeType;

    private String changeTypeText;

    private Integer changeScore;

    private Integer beforeScore;

    private Integer afterScore;

    private String bizType;

    private Long bizId;

    private String bizNo;

    private String reason;

    private Integer operatorType;

    private String operatorTypeText;

    private Long operatorId;

    private String operatorName;

    private LocalDateTime createTime;
}