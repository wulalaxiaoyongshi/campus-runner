package com.campus.runner.modules.review.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 信用分变更结果 VO。
 *
 * 这是内部返回对象，可用于业务日志、测试、接口返回。
 */
@Data
@Builder
public class CreditChangeResultVO {

    private Long accountId;

    private Long userId;

    private Integer subjectRole;

    private String subjectRoleText;

    private Long recordId;

    private String recordNo;

    private String ruleCode;

    private Integer changeType;

    private String changeTypeText;

    private Integer beforeScore;

    private Integer changeScore;

    private Integer afterScore;

    private String beforeLevelCode;

    private String beforeLevelText;

    private String afterLevelCode;

    private String afterLevelText;

    private String bizType;

    private Long bizId;

    private String bizNo;

    private String idempotentKey;

    /**
     * 是否为重复请求命中已有流水。
     */
    private Boolean duplicated;

    private LocalDateTime operationTime;

    private String message;
}