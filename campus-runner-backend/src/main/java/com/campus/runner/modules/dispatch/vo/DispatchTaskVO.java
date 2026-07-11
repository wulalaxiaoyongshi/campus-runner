package com.campus.runner.modules.dispatch.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 派单任务 VO。
 */
@Data
public class DispatchTaskVO {

    private Long id;

    private String taskNo;

    private String requestId;

    private Long schoolId;

    private Long campusId;

    private Long orderId;

    private String orderNo;

    private String dispatchType;

    private String dispatchTypeName;

    private String triggerSource;

    private String triggerSourceName;

    private Integer taskStatus;

    private String taskStatusName;

    private Long selectedRunnerId;

    private String selectedRunnerName;

    private BigDecimal selectedScore;

    private Integer candidateCount;

    private String failReason;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}